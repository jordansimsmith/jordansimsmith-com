import {
  act,
  cleanup,
  render,
  screen,
  waitFor,
  within,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { GamesProvider } from '../GamesProvider';
import { apiClient } from '../api/client';
import type {
  CatalogCard,
  FindCardAlternativesResponse,
  Game,
  GetCardResponse,
  ScanConfirmationRow,
  ScanDetail,
  ScanRow,
} from '../api/client';
import { ScanReview } from './ScanReview';

const REVIEW_REGIONS = [
  {
    id: 'set_code',
    display_name: 'Set code',
    x: 0,
    y: 0.9,
    width: 0.25,
    height: 0.1,
  },
  {
    id: 'set_symbol',
    display_name: 'Set symbol',
    x: 0.75,
    y: 0.535,
    width: 0.25,
    height: 0.1,
  },
];

const REGISTERED_GAMES: Game[] = [
  {
    id: 'mtg',
    display_name: 'Magic: The Gathering',
    language: 'en',
    scanning_enabled: true,
    csv_import_enabled: true,
    sifting_enabled: true,
    default_finish_id: 'normal',
    scan_review_image_regions: REVIEW_REGIONS,
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'foil', display_name: 'Foil' },
      { id: 'etched', display_name: 'Etched' },
    ],
  },
];

function card(
  externalId: string,
  overrides: Partial<CatalogCard> = {},
): CatalogCard {
  return {
    game: 'mtg',
    external_id: externalId,
    name: 'Lightning Bolt',
    set_code: '2x2',
    set_name: 'Double Masters 2022',
    collector_number: '117',
    image_urls: {
      small: 'https://image.test/small.jpg',
      normal: 'https://image.test/normal.jpg',
    },
    available_finishes: ['normal', 'foil'],
    ...overrides,
  };
}

const firstCard = card('product-1');
const secondCard = card('product-2', {
  set_code: 'm11',
  set_name: 'Magic 2011',
  collector_number: '149',
  image_urls: { small: null, normal: 'https://image.test/second.jpg' },
});
const thirdCard = card('product-3', {
  set_code: 'sta',
  set_name: 'Strixhaven Mystical Archive',
  collector_number: '42',
});

function row(overrides: Partial<ScanRow> = {}): ScanRow {
  return {
    scan_position: 1,
    filename: '001.jpg',
    size_bytes: 4,
    uploaded: true,
    status: 'suggested',
    needs_review: false,
    suggestions: [
      {
        external_id: firstCard.external_id,
        name: firstCard.name,
        score: 0.98,
      },
    ],
    source_url: 'data:image/svg+xml,source',
    ...overrides,
  };
}

function scan(rows: ScanRow[]): ScanDetail {
  return {
    scan_id: 'scan-reviewing',
    game: 'mtg',
    status: 'reviewing',
    condition: 'NM',
    finish: 'normal',
    row_count: rows.length,
    import_id: null,
    created_at: 1765420932,
    rows,
  };
}

function renderReview(
  detail: ScanDetail,
  options: {
    onDeleteRow?: (scanPosition: number) => Promise<void>;
    onConfirmScan?: (rows: ScanConfirmationRow[]) => Promise<void>;
    games?: Game[];
  } = {},
) {
  const onDeleteRow =
    options.onDeleteRow ?? vi.fn().mockResolvedValue(undefined);
  const onConfirmScan =
    options.onConfirmScan ?? vi.fn().mockResolvedValue(undefined);
  const rendered = render(
    <MantineProvider>
      <GamesProvider initialGames={options.games ?? REGISTERED_GAMES}>
        <ScanReview
          scan={detail}
          confirmationPending={false}
          onDeleteRow={onDeleteRow}
          onConfirmScan={onConfirmScan}
        />
      </GamesProvider>
    </MantineProvider>,
  );
  return { ...rendered, onDeleteRow, onConfirmScan };
}

function mockSuggestionLookup(
  selectedCard = firstCard,
  alternatives: CatalogCard[] = [firstCard, secondCard],
  nextContinuation: string | null = null,
) {
  const detail = vi
    .spyOn(apiClient, 'getCard')
    .mockResolvedValue({ card: selectedCard, fetchtcg_cards: {} });
  const findAlternatives = vi
    .spyOn(apiClient, 'findCardAlternatives')
    .mockResolvedValue({
      cards: alternatives,
      next_continuation: nextContinuation,
    });
  vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
    cards: [],
    next_continuation: null,
  });
  return { detail, findAlternatives };
}

describe('ScanReview', () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('loads the exact suggestion and displays catalog metadata and configured regions', async () => {
    const { detail, findAlternatives } = mockSuggestionLookup();

    renderReview(scan([row()]));

    expect(
      await screen.findByRole('heading', { name: 'Lightning Bolt' }),
    ).toBeDefined();
    expect(screen.getAllByText('Double Masters 2022 · 2X2 #117')).toHaveLength(
      3,
    );
    expect(screen.getByText('Normal available')).toBeDefined();
    expect(screen.getByAltText('Scanned 001.jpg')).toHaveProperty(
      'src',
      'data:image/svg+xml,source',
    );
    expect(screen.getByAltText('Lightning Bolt reference')).toHaveProperty(
      'src',
      'https://image.test/normal.jpg',
    );
    expect(screen.getByText('Your scan · Set code')).toBeDefined();
    expect(screen.getByText('Reference · Set symbol')).toBeDefined();
    expect(detail).toHaveBeenCalledWith({
      game: 'mtg',
      external_id: firstCard.external_id,
    });
    expect(findAlternatives).toHaveBeenCalledWith({
      game: 'mtg',
      external_id: firstCard.external_id,
      finish: 'normal',
    });
    expect(screen.queryByText(/scryfall/i)).toBeNull();
  });

  it('keeps an exact suggestion selected when the scan finish is unavailable', async () => {
    const user = userEvent.setup();
    const ineligibleCard = card('product-1', { available_finishes: ['foil'] });
    mockSuggestionLookup(ineligibleCard, [secondCard]);

    renderReview(scan([row()]));

    expect(await screen.findByText('Normal unavailable')).toBeDefined();
    expect(screen.getAllByText('Double Masters 2022 · 2X2 #117')).toHaveLength(
      3,
    );
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', true);

    await user.click(
      within(screen.getByLabelText('Printings')).getByRole('button', {
        name: /M11.*#149/,
      }),
    );

    expect(screen.getByText('Normal available')).toBeDefined();
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);
  });

  it('moveSuggestionShouldCycleRankedSuggestionsAndPreservePrintingAndRowNavigation', async () => {
    // arrange
    const user = userEvent.setup();
    const cards = [firstCard, secondCard, thirdCard];
    const { detail, findAlternatives } = mockSuggestionLookup();
    detail.mockImplementation(async ({ external_id }) => ({
      card: cards.find((candidate) => candidate.external_id === external_id)!,
      fetchtcg_cards: {},
    }));
    findAlternatives.mockImplementation(async ({ external_id }) => ({
      cards:
        external_id === secondCard.external_id
          ? [secondCard, thirdCard]
          : [firstCard, secondCard],
      next_continuation: null,
    }));
    renderReview(
      scan([
        row({
          suggestions: [thirdCard, firstCard, secondCard].map(
            (candidate, index) => ({
              external_id: candidate.external_id,
              name: candidate.name,
              score: [0.6, 0.98, 0.8][index],
            }),
          ),
        }),
        row({ scan_position: 2, filename: '002.jpg' }),
      ]),
    );
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /M11.*#149/,
    });

    // act
    await user.keyboard('n');
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /STA.*#42/,
    });

    // assert
    expect(screen.getByText('Suggestion 2 of 3')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /M11.*#149/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    await user.keyboard('l');
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    expect(screen.getByText('Suggestion 2 of 3')).toBeDefined();
    await user.keyboard('jk');
    expect(screen.getByText('Suggestion 2 of 3')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    await user.keyboard('h');
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /M11.*#149/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');

    await user.keyboard('N');
    await waitFor(() =>
      expect(
        within(screen.getByLabelText('Printings'))
          .getByRole('button', { name: /2X2.*#117/ })
          .getAttribute('aria-pressed'),
      ).toBe('true'),
    );
    expect(screen.getByText('Suggestion 1 of 3')).toBeDefined();
    await user.keyboard('N');
    await waitFor(() =>
      expect(
        within(screen.getByLabelText('Printings'))
          .getByRole('button', { name: /STA.*#42/ })
          .getAttribute('aria-pressed'),
      ).toBe('true'),
    );
    expect(screen.getByText('Suggestion 3 of 3')).toBeDefined();
    await user.click(screen.getByRole('button', { name: 'Next suggestion' }));
    await waitFor(() =>
      expect(
        within(screen.getByLabelText('Printings'))
          .getByRole('button', { name: /2X2.*#117/ })
          .getAttribute('aria-pressed'),
      ).toBe('true'),
    );
    expect(screen.getByText('Suggestion 1 of 3')).toBeDefined();
    await user.click(
      screen.getByRole('button', { name: 'Previous suggestion' }),
    );
    await waitFor(() =>
      expect(
        within(screen.getByLabelText('Printings'))
          .getByRole('button', { name: /STA.*#42/ })
          .getAttribute('aria-pressed'),
      ).toBe('true'),
    );
    await user.keyboard('c');
    expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
    await user.keyboard('kn');
    expect(screen.getByText('Suggestion 1 of 3')).toBeDefined();
    expect(screen.getByText('0 of 2 confirmed')).toBeDefined();
    await waitFor(() =>
      expect(
        screen.getByRole('button', { name: 'Confirm match' }),
      ).toHaveProperty('disabled', false),
    );
  });

  it('chooseSuggestionShouldKeepItsHighlightWhileBrowsingPrintingsAndRestoreItsExactProduct', async () => {
    // arrange
    const user = userEvent.setup();
    const { detail, findAlternatives } = mockSuggestionLookup();
    detail.mockImplementation(async ({ external_id }) => ({
      card: external_id === firstCard.external_id ? firstCard : secondCard,
      fetchtcg_cards: {},
    }));
    findAlternatives.mockImplementation(async ({ external_id }) => ({
      cards: external_id === firstCard.external_id ? [firstCard] : [thirdCard],
      next_continuation: null,
    }));
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            external_id: candidate.external_id,
            name: candidate.name,
            score: 1 - index * 0.1,
          })),
        }),
      ]),
    );
    const suggestions = within(screen.getByLabelText('Identifier suggestions'));
    const printings = within(screen.getByLabelText('Printings'));
    const firstSuggestion = await suggestions.findByRole('button', {
      name: /2X2.*#117/,
    });
    const secondSuggestion = await suggestions.findByRole('button', {
      name: /M11.*#149/,
    });

    // act
    await user.click(secondSuggestion);
    await user.click(
      await printings.findByRole('button', { name: /STA.*#42/ }),
    );
    await user.keyboard('c');

    // assert
    expect(firstSuggestion.getAttribute('aria-pressed')).toBe('false');
    expect(secondSuggestion.getAttribute('aria-pressed')).toBe('true');
    expect(secondSuggestion.querySelector('img')?.getAttribute('src')).toBe(
      secondCard.image_urls.normal,
    );
    expect(
      printings
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    expect(screen.getByText('1 of 1 confirmed')).toBeDefined();

    await user.click(secondSuggestion);

    await waitFor(() =>
      expect(
        printings
          .getByRole('button', { name: /M11.*#149/ })
          .getAttribute('aria-pressed'),
      ).toBe('true'),
    );
    expect(screen.getByText('0 of 1 confirmed')).toBeDefined();
    expect(secondSuggestion.getAttribute('aria-pressed')).toBe('true');
    expect(detail).toHaveBeenCalledTimes(2);
  });

  it('chooseSuggestionShouldShowLookupErrorsAndRetryWhenSelected', async () => {
    // arrange
    const user = userEvent.setup();
    const { detail } = mockSuggestionLookup();
    detail.mockResolvedValueOnce({ card: firstCard, fetchtcg_cards: {} });
    detail.mockRejectedValueOnce(new Error('Suggestion lookup unavailable'));
    detail.mockResolvedValueOnce({ card: secondCard, fetchtcg_cards: {} });
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            external_id: candidate.external_id,
            name: candidate.name,
            score: 1 - index * 0.1,
          })),
        }),
      ]),
    );
    const suggestions = within(screen.getByLabelText('Identifier suggestions'));
    expect(await suggestions.findByRole('alert')).toHaveProperty(
      'textContent',
      'Suggestion lookup unavailable',
    );

    // act
    await user.click(
      suggestions.getByRole('button', {
        name: /Suggestion lookup unavailable/,
      }),
    );

    // assert
    const selected = await suggestions.findByRole('button', {
      name: /M11.*#149/,
    });
    expect(selected.getAttribute('aria-pressed')).toBe('true');
    expect(suggestions.queryByRole('alert')).toBeNull();
    await waitFor(() =>
      expect(
        screen.getByRole('button', { name: 'Confirm match' }),
      ).toHaveProperty('disabled', false),
    );
    expect(detail).toHaveBeenCalledTimes(3);
  });

  it('moveSuggestionShouldIgnoreStaleCardAndAlternativesResponsesWhenSwitchingQuickly', async () => {
    // arrange
    const user = userEvent.setup();
    let resolveCard!: (response: GetCardResponse) => void;
    let resolveAlternatives!: (response: FindCardAlternativesResponse) => void;
    const pendingCard = new Promise<GetCardResponse>((resolve) => {
      resolveCard = resolve;
    });
    const pendingAlternatives = new Promise<FindCardAlternativesResponse>(
      (resolve) => {
        resolveAlternatives = resolve;
      },
    );
    const { detail, findAlternatives } = mockSuggestionLookup();
    detail.mockResolvedValueOnce({ card: firstCard, fetchtcg_cards: {} });
    detail.mockReturnValueOnce(pendingCard);
    detail.mockResolvedValueOnce({ card: thirdCard, fetchtcg_cards: {} });
    findAlternatives.mockResolvedValueOnce({
      cards: [firstCard],
      next_continuation: null,
    });
    findAlternatives.mockReturnValueOnce(pendingAlternatives);
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard, thirdCard].map(
            (candidate, index) => ({
              external_id: candidate.external_id,
              name: candidate.name,
              score: 1 - index * 0.1,
            }),
          ),
        }),
      ]),
    );
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /2X2.*#117/,
    });

    // act
    await user.keyboard('nn');
    await waitFor(() =>
      expect(findAlternatives).toHaveBeenCalledWith({
        game: 'mtg',
        external_id: thirdCard.external_id,
        finish: 'normal',
      }),
    );
    await act(async () =>
      resolveCard({ card: secondCard, fetchtcg_cards: {} }),
    );

    // assert
    expect(screen.getByText('Suggestion 3 of 3')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    expect(findAlternatives).not.toHaveBeenCalledWith({
      game: 'mtg',
      external_id: secondCard.external_id,
      finish: 'normal',
    });
    await user.keyboard('n');
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /M11.*#149/,
    });
    await act(async () =>
      resolveAlternatives({
        cards: [thirdCard],
        next_continuation: 'stale-page',
      }),
    );
    expect(screen.getByText('Suggestion 1 of 3')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings')).queryByRole('button', {
        name: /STA.*#42/,
      }),
    ).toBeNull();
    expect(
      screen.queryByRole('button', { name: 'Load more printings' }),
    ).toBeNull();
  });

  it('moveSuggestionShouldFinishLoadingPrintingsWhenNavigatingAwayAndBack', async () => {
    // arrange
    const user = userEvent.setup();
    let resolveAlternatives!: (response: FindCardAlternativesResponse) => void;
    const pendingAlternatives = new Promise<FindCardAlternativesResponse>(
      (resolve) => {
        resolveAlternatives = resolve;
      },
    );
    const { detail, findAlternatives } = mockSuggestionLookup();
    detail.mockResolvedValueOnce({ card: firstCard, fetchtcg_cards: {} });
    detail.mockResolvedValueOnce({ card: secondCard, fetchtcg_cards: {} });
    findAlternatives.mockResolvedValueOnce({
      cards: [firstCard],
      next_continuation: null,
    });
    findAlternatives.mockReturnValueOnce(pendingAlternatives);
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            external_id: candidate.external_id,
            name: candidate.name,
            score: 1 - index * 0.1,
          })),
        }),
        row({ scan_position: 2, filename: '002.jpg' }),
      ]),
    );
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /2X2.*#117/,
    });

    // act
    await user.keyboard('n');
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /M11.*#149/,
    });
    await user.keyboard('jk');
    await act(async () =>
      resolveAlternatives({
        cards: [secondCard, thirdCard],
        next_continuation: null,
      }),
    );
    await user.keyboard('l');

    // assert
    expect(screen.getByText('Suggestion 2 of 2')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
  });

  it('moveSuggestionShouldPauseShortcutsWhenEditingOrUsingModifiers', async () => {
    // arrange
    const user = userEvent.setup();
    const { detail } = mockSuggestionLookup();
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            external_id: candidate.external_id,
            name: candidate.name,
            score: 1 - index * 0.1,
          })),
        }),
      ]),
    );
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /2X2.*#117/,
    });

    // act
    await user.keyboard('/nN');
    await user.keyboard(
      '{Escape}{Control>}nN{/Control}{Alt>}nN{/Alt}{Meta>}nN{/Meta}',
    );

    // assert
    expect(screen.getByText('Suggestion 1 of 2')).toBeDefined();
    expect(detail).toHaveBeenCalledTimes(2);
  });

  it.each([0, 1])(
    'moveSuggestionShouldDoNothingWhenSuggestionCountIs%d',
    async (count) => {
      // arrange
      const user = userEvent.setup();
      const { detail } = mockSuggestionLookup();
      renderReview(
        scan([row({ suggestions: row().suggestions.slice(0, count) })]),
      );

      // act
      await user.keyboard('nN');

      // assert
      expect(detail).toHaveBeenCalledTimes(count);
      if (count === 0) {
        expect(
          screen.queryByRole('button', { name: 'Next suggestion' }),
        ).toBeNull();
      } else {
        expect(
          screen.getByRole('button', { name: 'Next suggestion' }),
        ).toHaveProperty('disabled', true);
        expect(
          screen.getByRole('button', { name: 'Previous suggestion' }),
        ).toHaveProperty('disabled', true);
      }
    },
  );

  it('searches and selects a product for a row without a recognition suggestion', async () => {
    const user = userEvent.setup();
    const counterspell = card('counterspell-id', {
      name: 'Counterspell',
      set_code: 'fdn',
      set_name: 'Foundations',
      collector_number: '153',
    });
    const alternateCounterspell = card('counterspell-alternate-id', {
      name: 'Counterspell',
      set_code: 'm10',
      set_name: 'Magic 2010',
      collector_number: '54',
    });
    const search = vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
      cards: [counterspell, alternateCounterspell],
      next_continuation: null,
    });
    vi.spyOn(apiClient, 'findCardAlternatives').mockResolvedValue({
      cards: [counterspell],
      next_continuation: null,
    });
    const noSuggestion = row({
      suggestions: [],
      needs_review: true,
      status: 'needs_review',
    });

    renderReview(scan([noSuggestion]));

    expect(
      await screen.findByRole('heading', { name: 'Manual selection required' }),
    ).toBeDefined();
    const searchInput = screen.getByRole('textbox', {
      name: 'Search catalog cards',
    });
    await user.type(searchInput, 'Counterspell');
    await waitFor(() =>
      expect(search).toHaveBeenCalledWith({
        game: 'mtg',
        query: 'Counterspell',
        finish: 'normal',
      }),
    );
    const searchResults = screen.getByLabelText('Catalog results');
    const searchResult = within(searchResults).getByRole('button', {
      name: /Counterspell.*FDN #153/,
    });
    expect(within(searchResult).getByText('Normal eligible')).toBeDefined();
    expect(searchResult.querySelector('img')?.getAttribute('src')).toBe(
      'https://image.test/small.jpg',
    );
    expect(
      within(searchResults).getAllByRole('button', { name: /Counterspell/ }),
    ).toHaveLength(2);
    await user.keyboard('{Enter}');

    expect(
      await screen.findByRole('heading', { name: 'Counterspell' }),
    ).toBeDefined();
    expect(screen.getAllByText('Foundations · FDN #153')).toHaveLength(2);
    expect(screen.queryByText('Magic 2010 · M10 #54')).toBeNull();
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);
  });

  it('clears row confirmation when the selected product changes', async () => {
    const user = userEvent.setup();
    mockSuggestionLookup();
    renderReview(scan([row()]));

    const confirm = await screen.findByRole('button', {
      name: 'Confirm match',
    });
    await user.click(confirm);
    expect(
      screen.getByRole('button', { name: 'Match confirmed' }),
    ).toBeDefined();

    await user.click(
      within(screen.getByLabelText('Printings')).getByRole('button', {
        name: /M11.*#149/,
      }),
    );

    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);
    expect(screen.getByText('0 of 1 confirmed')).toBeDefined();
  });

  it('loads more alternatives and keeps search to one page', async () => {
    const user = userEvent.setup();
    mockSuggestionLookup(
      firstCard,
      [firstCard, secondCard],
      'alternative-next',
    );
    const findAlternatives = vi.spyOn(apiClient, 'findCardAlternatives');
    findAlternatives.mockResolvedValueOnce({
      cards: [firstCard, secondCard],
      next_continuation: 'alternative-next',
    });
    findAlternatives.mockResolvedValueOnce({
      cards: [thirdCard],
      next_continuation: null,
    });
    const findCards = vi.spyOn(apiClient, 'searchCards');
    findCards.mockResolvedValueOnce({
      cards: [firstCard, secondCard],
      next_continuation: 'search-next',
    });

    renderReview(scan([row()]));
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /M11.*#149/,
    });
    await user.click(
      screen.getByRole('button', { name: 'Load more printings' }),
    );
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /STA.*#42/,
    });
    expect(
      within(screen.getByLabelText('Printings')).getAllByRole('button'),
    ).toHaveLength(3);

    const searchInput = screen.getByRole('textbox', {
      name: 'Search catalog cards',
    });
    await user.type(searchInput, 'Bolt');
    await waitFor(() =>
      expect(findCards).toHaveBeenCalledWith({
        game: 'mtg',
        query: 'Bolt',
        finish: 'normal',
      }),
    );
    await screen.findByLabelText('Catalog results');
    expect(
      within(screen.getByLabelText('Catalog results')).getAllByRole('button', {
        name: /Lightning Bolt/,
      }),
    ).toHaveLength(2);
    expect(findCards).toHaveBeenCalledTimes(1);
    expect(
      screen.queryByRole('button', { name: 'Load more results' }),
    ).toBeNull();

    await user.clear(searchInput);
    await user.type(searchInput, 'B');
    await waitFor(() =>
      expect(screen.queryByLabelText('Catalog results')).toBeNull(),
    );
  });

  it('preserves the confirmed selection and loaded printings when a continuation is invalid', async () => {
    // arrange
    const user = userEvent.setup();
    mockSuggestionLookup(
      firstCard,
      [firstCard, secondCard],
      'invalid-continuation',
    );
    const findAlternatives = vi.spyOn(apiClient, 'findCardAlternatives');
    findAlternatives.mockResolvedValueOnce({
      cards: [firstCard, secondCard],
      next_continuation: 'invalid-continuation',
    });
    findAlternatives.mockRejectedValueOnce(
      new Error('continuation is invalid'),
    );
    const { onConfirmScan } = renderReview(scan([row()]));
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /M11.*#149/,
    });
    await user.click(screen.getByRole('button', { name: 'Confirm match' }));

    // act
    await user.click(
      screen.getByRole('button', { name: 'Load more printings' }),
    );

    // assert
    expect(await screen.findByText('continuation is invalid')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings')).getAllByRole('button', {
        name: /#(117|149)/,
      }),
    ).toHaveLength(2);
    expect(screen.getByText('1 of 1 confirmed')).toBeDefined();
    expect(findAlternatives).toHaveBeenLastCalledWith({
      game: 'mtg',
      external_id: firstCard.external_id,
      finish: 'normal',
      continuation: 'invalid-continuation',
    });
    await user.click(screen.getByRole('button', { name: 'Confirm scan' }));
    await waitFor(() => expect(onConfirmScan).toHaveBeenCalledTimes(1));
    expect(onConfirmScan).toHaveBeenCalledWith([
      {
        scan_position: 1,
        external_id: firstCard.external_id,
      },
    ]);
  });

  it('keeps a valid product selectable after related-printing lookup fails', async () => {
    const user = userEvent.setup();
    vi.spyOn(apiClient, 'getCard').mockResolvedValue({
      card: firstCard,
      fetchtcg_cards: {},
    });
    vi.spyOn(apiClient, 'findCardAlternatives').mockRejectedValue(
      new Error('catalog is temporarily unavailable'),
    );
    vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
      cards: [],
      next_continuation: null,
    });

    renderReview(scan([row()]));

    expect(
      await screen.findByText('catalog is temporarily unavailable'),
    ).toBeDefined();
    expect(screen.getAllByText('Double Masters 2022 · 2X2 #117')).toHaveLength(
      3,
    );
    const confirm = screen.getByRole('button', { name: 'Confirm match' });
    expect(confirm).toHaveProperty('disabled', false);
    await user.click(confirm);
    expect(screen.getByText('1 of 1 confirmed')).toBeDefined();
  });

  it('clears search results when the selected row changes', async () => {
    const user = userEvent.setup();
    mockSuggestionLookup();
    vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
      cards: [thirdCard],
      next_continuation: null,
    });

    renderReview(scan([row(), row({ scan_position: 2, filename: '002.jpg' })]));

    const searchInput = screen.getByRole('textbox', {
      name: 'Search catalog cards',
    });
    await user.type(searchInput, 'Archive');
    await screen.findByLabelText('Catalog results');
    await user.click(
      within(screen.getByRole('region', { name: 'Scan cards' })).getByRole(
        'button',
        { name: /^2 Lightning Bolt/ },
      ),
    );

    await waitFor(() => {
      expect(searchInput).toHaveProperty('value', '');
      expect(screen.queryByLabelText('Catalog results')).toBeNull();
    });
  });

  it('shows a missing-image state and uses game-configured image regions', async () => {
    const noImage = card('product-1', {
      image_urls: { small: null, normal: null },
    });
    mockSuggestionLookup(noImage, [noImage]);
    const games: Game[] = [
      {
        ...REGISTERED_GAMES[0],
        scan_review_image_regions: [
          {
            id: 'collector_number',
            display_name: 'Collector number',
            x: 0.1,
            y: 0.9,
            width: 0.3,
            height: 0.06,
          },
        ],
      },
    ];

    renderReview(scan([row()]), { games });

    expect(
      await screen.findByRole('img', {
        name: 'Lightning Bolt reference unavailable',
      }),
    ).toBeDefined();
    expect(screen.getByText('Your scan · Collector number')).toBeDefined();
    expect(screen.getByText('Reference · Collector number')).toBeDefined();
    expect(screen.queryByText('Your scan · Set code')).toBeNull();
  });

  it('submits the catalog identity and metadata for every confirmed row', async () => {
    const user = userEvent.setup();
    const secondRow = row({
      scan_position: 2,
      filename: '002.jpg',
      suggestions: [
        {
          external_id: secondCard.external_id,
          name: secondCard.name,
          score: 0.7,
        },
      ],
    });
    vi.spyOn(apiClient, 'getCard').mockImplementation(
      async ({ external_id }) => ({
        card: external_id === firstCard.external_id ? firstCard : secondCard,
        fetchtcg_cards: {},
      }),
    );
    vi.spyOn(apiClient, 'findCardAlternatives').mockImplementation(
      async ({ external_id }) => ({
        cards: [external_id === firstCard.external_id ? firstCard : secondCard],
        next_continuation: null,
      }),
    );
    vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
      cards: [],
      next_continuation: null,
    });
    const onConfirmScan = vi.fn().mockResolvedValue(undefined);
    renderReview(scan([row(), secondRow]), { onConfirmScan });

    await user.click(
      await screen.findByRole('button', { name: 'Confirm match' }),
    );
    await user.click(
      await screen.findByRole('button', { name: 'Confirm match' }),
    );
    await user.click(screen.getByRole('button', { name: 'Confirm scan' }));

    await waitFor(() => expect(onConfirmScan).toHaveBeenCalledTimes(1));
    expect(onConfirmScan).toHaveBeenCalledWith([
      {
        scan_position: 1,
        external_id: 'product-1',
      },
      {
        scan_position: 2,
        external_id: 'product-2',
      },
    ]);
  });

  it('preserves row navigation, product shortcuts, and explicit deletion', async () => {
    const user = userEvent.setup();
    mockSuggestionLookup();
    const onDeleteRow = vi.fn().mockResolvedValue(undefined);
    renderReview(
      scan([row(), row({ scan_position: 2, filename: '002.jpg' })]),
      {
        onDeleteRow,
      },
    );

    await screen.findByRole('button', { name: 'Confirm match' });
    await user.keyboard('j');
    expect(screen.getByText('Card 2 of 2')).toBeDefined();
    await user.keyboard('k');
    await user.keyboard('l');
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /Lightning Bolt.*M11 #149/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    await user.keyboard('/');
    expect(document.activeElement).toBe(
      screen.getByRole('textbox', { name: 'Search catalog cards' }),
    );
    await user.keyboard('{Escape}');
    await user.click(screen.getByRole('button', { name: 'Delete card' }));
    await waitFor(() => expect(onDeleteRow).toHaveBeenCalledWith(1));
  });
});
