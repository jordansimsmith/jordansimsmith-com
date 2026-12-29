import { useCallback, useEffect, useRef, useState } from 'react';
import { preload } from 'react-dom';
import {
  Badge,
  Box,
  Button,
  Group,
  Modal,
  Paper,
  Progress,
  Stack,
  Text,
} from '@mantine/core';
import {
  IconAlertCircle,
  IconCircleCheck,
  IconSparkles,
} from '@tabler/icons-react';
import { apiClient } from '../api/client';
import type {
  CatalogCard,
  FindCardAlternativesResponse,
  Finish,
  ScanConfirmationRow,
  ScanDetail,
  ScanRow,
} from '../api/client';
import { useGames } from '../GamesProvider';
import { findScanConfirmationWarnings } from '../domain/scan-confirmation-warnings';
import classes from './ScanReview.module.css';
import { ScanReviewPanels, type ReviewSelection } from './ScanReviewPanels';

interface ScanReviewProps {
  scan: ScanDetail;
  confirmationPending: boolean;
  onDeleteRow: (scanPosition: number) => Promise<void>;
  onConfirmScan: (rows: ScanConfirmationRow[]) => Promise<void>;
}

interface Printings extends FindCardAlternativesResponse {
  loading: boolean;
  error: string | null;
}

interface ReviewRow {
  source: ScanRow;
  suggestionIndex: number;
  selection: ReviewSelection | undefined;
  anchorExternalId: string | undefined;
  printings: Record<string, Printings>;
}

function createReviewRow(row: ScanRow, finish: Finish): ReviewRow {
  const suggestions = [...row.suggestions].sort(
    (left, right) => right.score - left.score,
  );
  const suggestionIndex = Math.max(
    0,
    suggestions.findIndex((suggestion) =>
      suggestion.card.available_finishes.includes(finish),
    ),
  );
  const card = suggestions[suggestionIndex]?.card;
  return {
    source: { ...row, suggestions },
    suggestionIndex,
    selection: card === undefined ? undefined : { card, confirmed: false },
    anchorExternalId: card?.external_id,
    printings: {},
  };
}

function QueueStatusIcon({
  confirmed,
  attention,
}: {
  confirmed: boolean;
  attention: boolean;
}) {
  const Icon = confirmed
    ? IconCircleCheck
    : attention
      ? IconAlertCircle
      : IconSparkles;
  return <Icon size={15} stroke={1.8} aria-hidden="true" />;
}

function ReviewSummary({
  scan,
  confirmedCount,
  rowCount,
  canConfirm,
  confirming,
  confirmError,
  onConfirm,
}: {
  scan: ScanDetail;
  confirmedCount: number;
  rowCount: number;
  canConfirm: boolean;
  confirming: boolean;
  confirmError: string | null;
  onConfirm: () => void;
}) {
  const { getFinish } = useGames();
  const progress = rowCount === 0 ? 0 : (confirmedCount / rowCount) * 100;

  return (
    <Paper
      component="section"
      aria-label="Scan summary"
      withBorder
      radius="md"
      p="md"
    >
      <Stack gap="md">
        <Group justify="space-between" gap="sm" wrap="wrap">
          <Group gap="sm">
            <Text fw={600} size="sm">
              Scan summary
            </Text>
            <Badge variant="light" color="yellow">
              review
            </Badge>
          </Group>
          <Text size="sm" c="dimmed">
            {scan.row_count} {scan.row_count === 1 ? 'card' : 'cards'}
          </Text>
        </Group>
        <Group gap="sm">
          <Badge variant="light">{scan.condition}</Badge>
          <Badge variant="light">{getFinish(scan.game, scan.finish)}</Badge>
        </Group>
        <Stack gap="xs">
          <Group justify="space-between" gap="sm" wrap="wrap">
            <Text size="sm">
              {confirmedCount} of {rowCount} confirmed
            </Text>
            <Button
              color="teal"
              loading={confirming}
              disabled={!canConfirm || confirming}
              title="Confirm scan (Shift+C)"
              aria-keyshortcuts="Shift+C"
              onClick={onConfirm}
            >
              Confirm scan
            </Button>
          </Group>
          <Progress
            value={progress}
            size="sm"
            color="teal"
            aria-label="Review confirmation progress"
          />
        </Stack>
        {confirmError && (
          <Text size="sm" c="red.7" role="alert">
            {confirmError}
          </Text>
        )}
      </Stack>
    </Paper>
  );
}

export function ScanReview({
  scan,
  confirmationPending,
  onDeleteRow,
  onConfirmScan,
}: ScanReviewProps) {
  const { getFinish, getGame } = useGames();
  const game = getGame(scan.game);
  const finishName = getFinish(scan.game, scan.finish);
  const [rows, setRows] = useState(() =>
    [...scan.rows]
      .sort((left, right) => left.scan_position - right.scan_position)
      .map((row) => createReviewRow(row, scan.finish)),
  );
  const [selectedIndex, setSelectedIndex] = useState(0);
  const [pendingSpecialConfirmation, setPendingSpecialConfirmation] = useState<{
    position: number;
    externalId: string;
  } | null>(null);
  const [operation, setOperation] = useState<{
    kind: 'delete' | 'confirm';
    pending: boolean;
    error: string | null;
  } | null>(null);
  const [search, setSearch] = useState('');
  const [searchState, setSearchState] = useState<{
    cards: CatalogCard[];
    loading: boolean;
    error: string | null;
  }>({ cards: [], loading: false, error: null });
  const loadedRows = useRef(new Set<number>());
  const searchRef = useRef<HTMLInputElement>(null);
  const queueListRef = useRef<HTMLDivElement>(null);
  const rowRefs = useRef<Array<HTMLButtonElement | null>>([]);
  const currentRow = rows[selectedIndex];
  const selectedRow = currentRow?.source;
  const selectedPosition = selectedRow?.scan_position;
  const nextIndex = rows.findIndex(
    (row, index) => index > selectedIndex && row.selection?.confirmed !== true,
  );
  const nextRow = rows[nextIndex];
  const nextSourceImage = nextRow?.source.source_url;
  const nextReferenceImage = nextRow?.selection?.card.image_urls.normal;
  const suggestions = selectedRow?.suggestions ?? [];
  const suggestionIndex = currentRow?.suggestionIndex ?? 0;
  const selectedSelection = currentRow?.selection;
  const printings =
    currentRow?.anchorExternalId === undefined
      ? undefined
      : currentRow.printings[currentRow.anchorExternalId];
  const products = printings?.cards ?? [];
  const selectedProducts =
    selectedSelection &&
    !products.some(
      (card) => card.external_id === selectedSelection.card.external_id,
    )
      ? [selectedSelection.card, ...products]
      : products;
  const selectedProductIndex = selectedSelection
    ? selectedProducts.findIndex(
        (card) => card.external_id === selectedSelection.card.external_id,
      )
    : -1;
  const selectedFinishAvailable =
    selectedSelection?.card.available_finishes.includes(scan.finish) ?? false;
  const confirmedCount = rows.filter((row) => row.selection?.confirmed).length;
  const controlsDisabled = confirmationPending || operation?.pending === true;
  const confirming = operation?.kind === 'confirm' && operation.pending;
  const confirmError = operation?.kind === 'confirm' ? operation.error : null;
  const deleteError = operation?.kind === 'delete' ? operation.error : null;
  const canConfirm =
    rows.length > 0 && confirmedCount === rows.length && !controlsDisabled;
  const confirmationWarnings = selectedSelection
    ? findScanConfirmationWarnings(game, selectedSelection.card)
    : [];
  const specialConfirmationOpened =
    pendingSpecialConfirmation !== null &&
    pendingSpecialConfirmation.position === selectedPosition &&
    pendingSpecialConfirmation.externalId ===
      selectedSelection?.card.external_id &&
    !controlsDisabled;

  useEffect(() => {
    setPendingSpecialConfirmation(null);
  }, [selectedPosition, selectedSelection?.card.external_id, controlsDisabled]);

  useEffect(() => {
    if (!specialConfirmationOpened) {
      rowRefs.current[selectedIndex]?.focus({ preventScroll: true });
    }
  }, [specialConfirmationOpened, selectedIndex]);

  useEffect(() => {
    for (const image of [nextSourceImage, nextReferenceImage]) {
      if (image) {
        preload(image, { as: 'image', fetchPriority: 'high' });
      }
    }
  }, [nextSourceImage, nextReferenceImage]);

  const updateRow = useCallback(
    (position: number, update: (row: ReviewRow) => ReviewRow) => {
      setRows((previous) =>
        previous.map((row) =>
          row.source.scan_position === position ? update(row) : row,
        ),
      );
    },
    [],
  );

  const findPrintings = useCallback(
    async (position: number, externalId: string, continuation?: string) => {
      updateRow(position, (row) => ({
        ...row,
        printings: {
          ...row.printings,
          [externalId]: {
            cards: row.printings[externalId]?.cards ?? [],
            next_continuation:
              row.printings[externalId]?.next_continuation ?? null,
            loading: true,
            error: null,
          },
        },
      }));
      try {
        const response = await apiClient.findCardAlternatives({
          game: scan.game,
          external_id: externalId,
          finish: scan.finish,
          ...(continuation === undefined ? {} : { continuation }),
        });
        updateRow(position, (row) => ({
          ...row,
          printings: {
            ...row.printings,
            [externalId]: {
              cards:
                continuation === undefined
                  ? response.cards
                  : [...row.printings[externalId].cards, ...response.cards],
              next_continuation: response.next_continuation,
              loading: false,
              error: null,
            },
          },
        }));
      } catch (error: unknown) {
        updateRow(position, (row) => ({
          ...row,
          printings: {
            ...row.printings,
            [externalId]: {
              ...row.printings[externalId],
              loading: false,
              error:
                error instanceof Error
                  ? error.message
                  : 'Printing lookup failed',
            },
          },
        }));
      }
    },
    [scan.game, scan.finish, updateRow],
  );

  useEffect(() => {
    if (!selectedRow || loadedRows.current.has(selectedRow.scan_position)) {
      return;
    }
    loadedRows.current.add(selectedRow.scan_position);
    for (const suggestion of selectedRow.suggestions) {
      void findPrintings(
        selectedRow.scan_position,
        suggestion.card.external_id,
      );
    }
  }, [selectedRow, findPrintings]);

  useEffect(() => {
    setSearch('');
    setSearchState({ cards: [], loading: false, error: null });
    const queueList = queueListRef.current;
    const selectedItem = rowRefs.current[selectedIndex];
    if (!queueList || !selectedItem) {
      return;
    }
    queueList.scrollTop = selectedItem.offsetTop;
    queueList.scrollLeft = selectedItem.offsetLeft;
  }, [selectedPosition, selectedIndex]);

  useEffect(() => {
    const query = search.trim();
    setSearchState({ cards: [], loading: query.length >= 2, error: null });
    if (query.length < 2) {
      return;
    }
    let cancelled = false;
    async function searchCatalog() {
      try {
        const response = await apiClient.searchCards({
          game: scan.game,
          query,
          finish: scan.finish,
        });
        if (!cancelled) {
          setSearchState({
            cards: response.cards,
            loading: false,
            error: null,
          });
        }
      } catch (error: unknown) {
        if (!cancelled) {
          setSearchState({
            cards: [],
            loading: false,
            error:
              error instanceof Error ? error.message : 'Card search failed',
          });
        }
      }
    }
    const timer = window.setTimeout(() => {
      void searchCatalog();
    }, 250);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [search, selectedPosition, scan.game, scan.finish]);

  const moveRow = (change: number) => {
    setSelectedIndex((index) =>
      Math.max(0, Math.min(rows.length - 1, index + change)),
    );
  };

  const chooseSuggestion = (index: number) => {
    const card = suggestions[index].card;
    if (
      index === suggestionIndex &&
      selectedSelection?.card.external_id === card.external_id &&
      currentRow.anchorExternalId === card.external_id
    ) {
      return;
    }
    updateRow(selectedPosition!, (row) => ({
      ...row,
      suggestionIndex: index,
      selection: { card, confirmed: false },
      anchorExternalId: card.external_id,
    }));
    setSearch('');
  };

  const moveSuggestion = (change: number) => {
    for (let offset = 1; offset < suggestions.length; offset += 1) {
      const index =
        (suggestionIndex + change * offset + suggestions.length) %
        suggestions.length;
      if (suggestions[index].card.available_finishes.includes(scan.finish)) {
        chooseSuggestion(index);
        return;
      }
    }
  };

  const chooseProduct = (card: CatalogCard) => {
    if (selectedSelection?.card.external_id === card.external_id) {
      return;
    }
    updateRow(selectedPosition!, (row) => ({
      ...row,
      selection: { card, confirmed: false },
    }));
  };

  const moveProduct = (change: number) => {
    const index = Math.max(
      0,
      Math.min(selectedProducts.length - 1, selectedProductIndex + change),
    );
    const card = selectedProducts[index];
    if (card) {
      chooseProduct(card);
    }
  };

  const selectSearchResult = (card: CatalogCard) => {
    updateRow(selectedPosition!, (row) => ({
      ...row,
      selection: { card, confirmed: false },
      anchorExternalId: card.external_id,
    }));
    setSearch('');
    if (!currentRow.printings[card.external_id]) {
      void findPrintings(selectedPosition!, card.external_id);
    }
  };

  const loadMoreProducts = () => {
    if (printings?.next_continuation && !printings.loading) {
      void findPrintings(
        selectedPosition!,
        currentRow.anchorExternalId!,
        printings.next_continuation,
      );
    }
  };

  const confirmCurrent = () => {
    if (
      !selectedSelection ||
      selectedSelection.confirmed ||
      !selectedFinishAvailable ||
      controlsDisabled
    ) {
      return;
    }
    if (confirmationWarnings.length > 0 && !specialConfirmationOpened) {
      setPendingSpecialConfirmation({
        position: selectedPosition!,
        externalId: selectedSelection.card.external_id,
      });
      return;
    }
    setPendingSpecialConfirmation(null);
    updateRow(selectedPosition!, (row) => ({
      ...row,
      selection: { ...selectedSelection, confirmed: true },
    }));
    if (nextIndex >= 0) {
      setSelectedIndex(nextIndex);
    }
  };

  const deleteCurrentRow = async () => {
    setOperation({ kind: 'delete', pending: true, error: null });
    try {
      await onDeleteRow(selectedPosition!);
      setRows((previous) =>
        previous.filter((row) => row.source.scan_position !== selectedPosition),
      );
      setSelectedIndex((index) =>
        Math.max(0, Math.min(index, rows.length - 2)),
      );
      setOperation(null);
    } catch (error: unknown) {
      setOperation({
        kind: 'delete',
        pending: false,
        error: error instanceof Error ? error.message : 'Card deletion failed',
      });
    }
  };

  const confirmScan = async () => {
    setOperation({ kind: 'confirm', pending: true, error: null });
    try {
      await onConfirmScan(
        rows.map((row) => ({
          scan_position: row.source.scan_position,
          external_id: row.selection!.card.external_id,
        })),
      );
      setOperation(null);
    } catch (error: unknown) {
      setOperation({
        kind: 'confirm',
        pending: false,
        error:
          error instanceof Error ? error.message : 'Scan confirmation failed',
      });
    }
  };

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setPendingSpecialConfirmation(null);
        if (event.target instanceof HTMLElement) {
          event.target.blur();
        }
        searchRef.current?.blur();
        return;
      }
      const target = event.target;
      if (
        controlsDisabled ||
        event.metaKey ||
        event.ctrlKey ||
        event.altKey ||
        target instanceof HTMLInputElement ||
        target instanceof HTMLTextAreaElement ||
        target instanceof HTMLSelectElement ||
        (target instanceof HTMLElement && target.isContentEditable)
      ) {
        return;
      }
      switch (event.key) {
        case '/':
          event.preventDefault();
          searchRef.current?.focus();
          searchRef.current?.select();
          break;
        case 'j':
          event.preventDefault();
          moveRow(1);
          break;
        case 'k':
          event.preventDefault();
          moveRow(-1);
          break;
        case 'n':
          event.preventDefault();
          moveSuggestion(1);
          break;
        case 'N':
          event.preventDefault();
          moveSuggestion(-1);
          break;
        case 'h':
          event.preventDefault();
          moveProduct(-1);
          break;
        case 'l':
          event.preventDefault();
          moveProduct(1);
          break;
        case 'c':
        case 'C':
          event.preventDefault();
          if (event.repeat) {
            break;
          }
          if (event.shiftKey) {
            if (canConfirm) {
              void confirmScan();
            }
          } else if (event.key === 'c') {
            confirmCurrent();
          }
          break;
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  });

  if (confirmationPending) {
    return (
      <Paper
        component="section"
        aria-label="Scan confirmation"
        aria-busy="true"
        withBorder
        radius="md"
        p="md"
      >
        <Stack gap="sm">
          <Group justify="space-between" gap="sm">
            <Text fw={600} size="sm">
              Confirming scan
            </Text>
            <Badge variant="light" color="blue">
              confirming
            </Badge>
          </Group>
          <Text size="sm" c="dimmed">
            Creating an import from the selected printings.
          </Text>
          <Progress
            value={100}
            animated
            aria-label="Scan confirmation progress"
          />
        </Stack>
      </Paper>
    );
  }

  if (!selectedRow) {
    return (
      <Stack gap="md" data-scan-review data-scan-review-editable>
        <ReviewSummary
          scan={scan}
          confirmedCount={confirmedCount}
          rowCount={rows.length}
          canConfirm={canConfirm}
          confirming={confirming}
          confirmError={confirmError}
          onConfirm={() => void confirmScan()}
        />
        <Paper withBorder radius="md" p="md">
          <Text>There are no scan rows available for review.</Text>
        </Paper>
      </Stack>
    );
  }

  return (
    <Stack gap="md" data-scan-review data-scan-review-editable>
      <ReviewSummary
        scan={scan}
        confirmedCount={confirmedCount}
        rowCount={rows.length}
        canConfirm={canConfirm}
        confirming={confirming}
        confirmError={confirmError}
        onConfirm={() => void confirmScan()}
      />

      <div className={classes.layout}>
        <Paper
          component="section"
          aria-label="Scan cards"
          withBorder
          radius="md"
          className={classes.queue}
        >
          <Box className={classes.queueHeader}>
            <Text fw={600} size="sm">
              Cards
            </Text>
          </Box>
          <Box ref={queueListRef} className={classes.queueList}>
            {rows.map((reviewRow, index) => {
              const row = reviewRow.source;
              const rowSelection = reviewRow.selection;
              const rowCard = rowSelection?.card;
              const rowConfirmed = rowSelection?.confirmed === true;
              const attention =
                row.needs_review ||
                !rowCard ||
                !rowCard.available_finishes.includes(scan.finish);
              const rowName = rowCard?.name ?? 'Manual selection required';
              const rowMetadata = rowCard
                ? rowCard.set_code
                  ? `${rowCard.set_code.toUpperCase()} · ${rowCard.collector_number}`
                  : `${rowCard.set_name} · #${rowCard.collector_number}`
                : row.filename;
              return (
                <button
                  key={row.scan_position}
                  ref={(element) => {
                    rowRefs.current[index] = element;
                  }}
                  type="button"
                  aria-current={index === selectedIndex ? 'true' : undefined}
                  disabled={controlsDisabled}
                  className={`${classes.queueItem} ${index === selectedIndex ? classes.queueItemSelected : ''}`}
                  onClick={() => setSelectedIndex(index)}
                >
                  <span
                    className={`${classes.statusIcon} ${rowConfirmed ? classes.statusIconConfirmed : attention ? classes.statusIconAttention : classes.statusIconSuggested}`}
                  >
                    <QueueStatusIcon
                      confirmed={rowConfirmed}
                      attention={attention}
                    />
                  </span>
                  <span className={classes.queueItemText}>
                    <span className={classes.queueItemName}>
                      <strong>{row.scan_position}</strong> {rowName}
                    </span>
                    <small className={classes.queueItemMetadata}>
                      {rowMetadata}
                    </small>
                  </span>
                  <span className={classes.queueItemState}>
                    {rowConfirmed
                      ? 'Confirmed'
                      : attention
                        ? 'Needs review'
                        : 'Suggested match'}
                  </span>
                </button>
              );
            })}
          </Box>
        </Paper>

        <ScanReviewPanels
          selectedRow={selectedRow}
          selectedIndex={selectedIndex}
          rowCount={rows.length}
          suggestions={suggestions}
          suggestionIndex={suggestionIndex}
          selection={selectedSelection}
          products={selectedProducts}
          productIndex={selectedProductIndex}
          productContinuation={printings?.next_continuation ?? null}
          loadingMoreProducts={
            printings?.loading === true && products.length > 0
          }
          loading={printings?.loading === true && products.length === 0}
          error={printings?.error ?? undefined}
          finish={scan.finish}
          finishName={finishName}
          finishAvailable={selectedFinishAvailable}
          imageRegions={game.scan_review_image_regions}
          searchRef={searchRef}
          search={search}
          searchResults={searchState.cards}
          searching={searchState.loading}
          searchError={searchState.error}
          onMoveRow={moveRow}
          onMoveSuggestion={moveSuggestion}
          onChooseSuggestion={chooseSuggestion}
          onMoveProduct={moveProduct}
          onLoadMoreProducts={loadMoreProducts}
          onChooseProduct={chooseProduct}
          onSearchChange={setSearch}
          onSearchResult={selectSearchResult}
          onConfirm={confirmCurrent}
          onDelete={() => void deleteCurrentRow()}
          controlsDisabled={controlsDisabled}
        />
      </div>
      {deleteError && (
        <Text size="sm" c="red.7" role="alert">
          {deleteError}
        </Text>
      )}
      <Modal
        opened={specialConfirmationOpened}
        onClose={() => setPendingSpecialConfirmation(null)}
        title="Confirm special printing"
        returnFocus={false}
        centered
      >
        <Stack gap="md">
          <Text fw={600}>{selectedSelection?.card.name}</Text>
          <Group gap="xs">
            {confirmationWarnings.map((warning) => (
              <Badge key={warning} color="yellow" variant="light">
                {warning}
              </Badge>
            ))}
          </Group>
          <Text size="sm">
            Check the treatment or stamp on your card. Matching the set and
            number alone is not enough for this printing.
          </Text>
          <Text size="sm" c="dimmed">
            Press C again to confirm, or Esc to go back.
          </Text>
          <Group justify="flex-end">
            <Button
              variant="default"
              data-autofocus
              onClick={() => setPendingSpecialConfirmation(null)}
            >
              Cancel
            </Button>
            <Button color="teal" onClick={confirmCurrent}>
              Confirm special printing
            </Button>
          </Group>
        </Stack>
      </Modal>
    </Stack>
  );
}
