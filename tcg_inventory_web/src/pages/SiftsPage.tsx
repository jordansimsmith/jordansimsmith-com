import { useEffect, useRef, useState } from 'react';
import {
  Button,
  FileInput,
  Group,
  Select,
  Stack,
  Text,
  TextInput,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { useNavigate } from 'react-router-dom';
import { apiClient } from '../api/client';
import type { GameId, SiftSummary } from '../api/client';
import { useGames } from '../GamesProvider';
import { AppShellLayout } from '../layouts/AppShellLayout';
import {
  CollectionLoadingState,
  CollectionMessage,
  CollectionSurface,
} from '../components/CollectionSurface';
import { PageHeader } from '../components/PageHeader';
import { SiftTable } from '../components/SiftTable';
import classes from './SiftsPage.module.css';

export function SiftsPage() {
  const { games, getGame } = useGames();
  const siftGames = games.filter(({ sifting_enabled }) => sifting_enabled);
  const initialGame = siftGames[0] ?? null;
  const navigate = useNavigate();
  const [game, setGame] = useState<GameId | null>(initialGame?.id ?? null);
  const [file, setFile] = useState<File | null>(null);
  const [priceThreshold, setPriceThreshold] = useState(
    initialGame?.default_sift_price_threshold ?? '',
  );
  const [submitting, setSubmitting] = useState(false);
  const operationId = useRef<string | null>(null);
  const [sifts, setSifts] = useState<SiftSummary[]>([]);
  const [nextContinuation, setNextContinuation] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const selectedGame = games.find(({ id }) => id === game) ?? null;
  const canSift = selectedGame?.sifting_enabled ?? false;

  useEffect(() => {
    let cancelled = false;
    async function loadSifts() {
      try {
        const response = await apiClient.findSifts();
        if (!cancelled) {
          setSifts(response.sifts);
          setNextContinuation(response.next_continuation);
        }
      } catch (e) {
        if (!cancelled) {
          setError(e instanceof Error ? e.message : 'Failed to load sifts');
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    void loadSifts();
    return () => {
      cancelled = true;
    };
  }, []);

  async function handleLoadMore() {
    if (!nextContinuation || loadingMore) return;
    setLoadingMore(true);
    try {
      const response = await apiClient.findSifts({
        continuation: nextContinuation,
      });
      setSifts((previous) => [...previous, ...response.sifts]);
      setNextContinuation(response.next_continuation);
    } catch (e) {
      notifications.show({
        title: 'Could not load more sifts',
        message: e instanceof Error ? e.message : 'Failed to load more sifts',
        color: 'red',
      });
    } finally {
      setLoadingMore(false);
    }
  }

  async function handleCreate() {
    if (
      !file ||
      !game ||
      !canSift ||
      submitting ||
      priceThreshold.trim() === ''
    )
      return;
    setSubmitting(true);
    operationId.current ??= crypto.randomUUID();
    try {
      const csv = await file.text();
      const created = await apiClient.createSift(
        operationId.current,
        game,
        file.name,
        csv,
        priceThreshold.trim(),
      );
      navigate(`/sifts/${encodeURIComponent(created.sift_id)}`);
    } catch (e) {
      notifications.show({
        title: 'Could not create sift',
        message: e instanceof Error ? e.message : 'Failed to create sift',
        color: 'red',
      });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AppShellLayout>
      <Stack gap="lg">
        <PageHeader
          title="Sift"
          description="Upload collection CSV files and find cards at or above your price threshold."
        />
        <CollectionSurface
          ariaLabel="Sifts"
          toolbar={
            <Stack gap="xs">
              <div className={classes.form}>
                <Select
                  label="Game"
                  value={game}
                  data={games.map(({ id, display_name }) => ({
                    value: id,
                    label: display_name,
                  }))}
                  placeholder="Select game"
                  disabled={submitting || games.length === 0}
                  onChange={(value) => {
                    if (value !== game) {
                      setFile(null);
                      operationId.current = null;
                      setPriceThreshold(
                        value === null
                          ? ''
                          : (getGame(value).default_sift_price_threshold ?? ''),
                      );
                    }
                    setGame(value);
                  }}
                  allowDeselect={false}
                />
                <FileInput
                  label="CSV export"
                  placeholder={
                    canSift
                      ? 'CSV export'
                      : game === null
                        ? 'Select game first'
                        : 'Unavailable for this game'
                  }
                  value={file}
                  accept=".csv,text/csv"
                  clearable
                  disabled={!canSift || submitting}
                  onChange={(value) => {
                    setFile(value);
                    operationId.current = null;
                  }}
                />
                <TextInput
                  label="Minimum price (USD)"
                  inputMode="decimal"
                  autoComplete="off"
                  value={priceThreshold}
                  disabled={!canSift || submitting}
                  onChange={(event) => {
                    setPriceThreshold(event.currentTarget.value);
                    operationId.current = null;
                  }}
                />
                <Button
                  className={classes.create}
                  onClick={handleCreate}
                  loading={submitting}
                  disabled={!canSift || !file || priceThreshold.trim() === ''}
                >
                  Create sift
                </Button>
              </div>
              <Text size="xs" c="dimmed">
                {siftGames.length === 0
                  ? 'CSV sifting is unavailable for all registered games.'
                  : `CSV sifting is available for ${siftGames
                      .map(({ display_name }) => display_name)
                      .join(', ')}.`}
              </Text>
            </Stack>
          }
          footer={
            nextContinuation ? (
              <Group>
                <Button
                  variant="default"
                  onClick={handleLoadMore}
                  loading={loadingMore}
                >
                  Load more
                </Button>
              </Group>
            ) : undefined
          }
        >
          {loading && <CollectionLoadingState rows={3} />}
          {!loading && error && (
            <CollectionMessage
              title="Sifts could not be loaded"
              description={error}
              tone="error"
            />
          )}
          {!loading && !error && sifts.length === 0 && (
            <CollectionMessage
              title="No sifts yet."
              description="Choose a CSV file above to create your first sift."
            />
          )}
          {!loading && !error && sifts.length > 0 && (
            <SiftTable
              sifts={sifts}
              onOpen={(sift) =>
                navigate(`/sifts/${encodeURIComponent(sift.sift_id)}`)
              }
            />
          )}
        </CollectionSurface>
      </Stack>
    </AppShellLayout>
  );
}
