import {
  act,
  cleanup,
  fireEvent,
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
    default_sift_price_threshold: '0.30',
    default_finish_id: 'normal',
    scan_confirmation_name_keywords: [],
    scan_confirmation_set_keywords: [],
    scan_review_image_regions: REVIEW_REGIONS,
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'foil', display_name: 'Foil' },
      { id: 'etched', display_name: 'Etched' },
    ],
  },
];

const WARNING_GAMES: Game[] = [
  {
    ...REGISTERED_GAMES[0],
    id: 'pokemon',
    finishes: [
      ...REGISTERED_GAMES[0].finishes,
      { id: 'holofoil', display_name: 'Holofoil' },
    ],
    scan_confirmation_name_keywords: [
      'cosmos holo',
      'cracked ice',
      'promo',
      'stamp',
    ],
    scan_confirmation_set_keywords: ['promo'],
  },
  {
    ...REGISTERED_GAMES[0],
    id: 'pokemon_jp',
    finishes: [
      ...REGISTERED_GAMES[0].finishes,
      { id: 'holofoil', display_name: 'Holofoil' },
    ],
    scan_confirmation_name_keywords: ['quick ball', 'master ball', 'promo'],
    scan_confirmation_set_keywords: ['promo'],
  },
  {
    ...REGISTERED_GAMES[0],
    id: 'pokemon_cn',
    language: 'zh-Hans',
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'holofoil', display_name: 'Holofoil' },
    ],
    scan_confirmation_name_keywords: [
      'poke ball',
      'master ball',
      'slim pack',
      'jumbo pack',
      'reverse holo',
      'mirror holo',
      'promo',
    ],
    scan_confirmation_set_keywords: ['promo'],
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
        card: firstCard,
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
  alternatives: CatalogCard[] = [firstCard, secondCard],
  nextContinuation: string | null = null,
) {
  const getCard = vi.spyOn(apiClient, 'getCard');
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
  return { getCard, findAlternatives };
}

describe('ScanReview', () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('preloads only the next unconfirmed card images and advances the preload when confirming', async () => {
    // arrange
    const user = userEvent.setup();
    mockSuggestionLookup();
    const secondSourceImage = 'https://preload.test/scan-2.jpg';
    const secondReferenceImage = 'https://preload.test/reference-2.jpg';
    const thirdSourceImage = 'https://preload.test/scan-3.jpg';
    const thirdReferenceImage = 'https://preload.test/reference-3.jpg';
    function findPreloadedImages() {
      return Array.from(
        document.head.querySelectorAll(
          'link[rel="preload"][as="image"][fetchpriority="high"][href^="https://preload.test/"]',
        ),
        (link) => link.getAttribute('href'),
      );
    }
    renderReview(
      scan([
        row(),
        row({
          scan_position: 2,
          filename: '002.jpg',
          source_url: secondSourceImage,
          suggestions: [
            {
              card: { ...firstCard, available_finishes: ['foil'] },
              score: 0.99,
            },
            {
              card: {
                ...secondCard,
                image_urls: { small: null, normal: secondReferenceImage },
              },
              score: 0.9,
            },
          ],
        }),
        row({
          scan_position: 3,
          filename: '003.jpg',
          source_url: thirdSourceImage,
          suggestions: [
            {
              card: {
                ...thirdCard,
                image_urls: { small: null, normal: thirdReferenceImage },
              },
              score: 0.9,
            },
          ],
        }),
      ]),
    );

    // assert
    expect(findPreloadedImages()).toEqual([
      secondSourceImage,
      secondReferenceImage,
    ]);
    expect(screen.getByText('Card 1 of 3')).toBeDefined();

    // act
    await user.keyboard('c');

    // assert
    expect(findPreloadedImages()).toEqual([
      secondSourceImage,
      secondReferenceImage,
      thirdSourceImage,
      thirdReferenceImage,
    ]);
    expect(screen.getByText('Card 2 of 3')).toBeDefined();
    await user.keyboard('c');
    expect(screen.getByText('Card 3 of 3')).toBeDefined();
    expect(findPreloadedImages()).toHaveLength(4);
  });

  it('preloads the next scan without a reference image when manual selection is required', () => {
    // arrange
    mockSuggestionLookup();
    const sourceImage = 'https://manual-preload.test/scan-2.jpg';

    // act
    renderReview(
      scan([
        row(),
        row({
          scan_position: 2,
          filename: '002.jpg',
          source_url: sourceImage,
          suggestions: [],
        }),
      ]),
    );

    // assert
    expect(
      document.head.querySelectorAll(
        'link[rel="preload"][as="image"][fetchpriority="high"][href="https://manual-preload.test/scan-2.jpg"]',
      ),
    ).toHaveLength(1);
  });

  it.each([
    { layout: 'sidebar', offsetTop: 400, offsetLeft: 0 },
    { layout: 'phone selector', offsetTop: 0, offsetLeft: 660 },
  ])(
    'scrolls only the $layout to the start of the selected card when confirming',
    async ({ offsetTop, offsetLeft }) => {
      // arrange
      const user = userEvent.setup();
      mockSuggestionLookup();
      renderReview(
        scan([row(), row({ scan_position: 2, filename: '002.jpg' })]),
      );
      const queue = screen.getByRole('region', { name: 'Scan cards' });
      const nextItem = within(queue).getAllByRole('button')[1];
      const queueList = nextItem.parentElement!;
      queueList.scrollTop = 100;
      queueList.scrollLeft = 100;
      Object.defineProperty(nextItem, 'offsetTop', { value: offsetTop });
      Object.defineProperty(nextItem, 'offsetLeft', { value: offsetLeft });
      const scrollIntoView = vi.spyOn(Element.prototype, 'scrollIntoView');
      scrollIntoView.mockClear();
      const scrollTo = vi.spyOn(window, 'scrollTo');

      // act
      await user.keyboard('c');

      // assert
      expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
      expect(nextItem.getAttribute('aria-current')).toBe('true');
      expect(document.activeElement).toBe(nextItem);
      expect(queueList.scrollTop).toBe(offsetTop);
      expect(queueList.scrollLeft).toBe(offsetLeft);
      expect(scrollIntoView).not.toHaveBeenCalled();
      expect(scrollTo).not.toHaveBeenCalled();
    },
  );

  it.each([
    {
      game: 'pokemon',
      name: 'Abra - 063/165 (Cosmos Holo)',
      keyword: 'cosmos holo',
    },
    {
      game: 'pokemon_cn',
      name: 'Onix (Poke Ball Pattern)',
      keyword: 'poke ball',
    },
    {
      game: 'pokemon_cn',
      name: 'Onix (Master Ball Pattern)',
      keyword: 'master ball',
    },
    {
      game: 'pokemon_cn',
      name: 'Venusaur V (Slim Pack)',
      keyword: 'slim pack',
    },
    {
      game: 'pokemon_cn',
      name: 'Venusaur V (Jumbo Pack)',
      keyword: 'jumbo pack',
    },
    {
      game: 'pokemon_cn',
      name: 'Blipbug (Reverse Holo)',
      keyword: 'reverse holo',
    },
    {
      game: 'pokemon_cn',
      name: 'Leafeon (Mirror Holo)',
      keyword: 'mirror holo',
    },
  ])(
    'requires a fresh second C press for each $name printing',
    async ({ game, name, keyword }) => {
      // arrange
      const user = userEvent.setup();
      const games = WARNING_GAMES;
      const special = card('special-printing', {
        game,
        name,
        available_finishes: ['holofoil'],
      });
      mockSuggestionLookup([special]);
      const detail = {
        ...scan([
          row({ suggestions: [{ card: special, score: 0.98 }] }),
          row({
            scan_position: 2,
            filename: '002.jpg',
            suggestions: [{ card: special, score: 0.97 }],
          }),
        ]),
        game,
        finish: 'holofoil',
      };
      renderReview(detail, { games });

      // act / assert
      await user.keyboard('c');
      const dialog = await screen.findByRole('dialog', {
        name: 'Confirm special printing',
      });
      expect(within(dialog).getByText(keyword)).toBeDefined();
      expect(screen.getByText('0 of 2 confirmed')).toBeDefined();
      fireEvent.keyDown(window, { key: 'c', repeat: true });
      expect(screen.getByText('0 of 2 confirmed')).toBeDefined();
      await user.keyboard('{Escape}');
      await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
      expect(screen.getByText('0 of 2 confirmed')).toBeDefined();

      await user.keyboard('cc');
      await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
      expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
      fireEvent.keyDown(window, { key: 'c', repeat: true });
      expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
      await user.keyboard('c');
      expect(
        await screen.findByRole('dialog', { name: 'Confirm special printing' }),
      ).toBeDefined();
      expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
      await user.keyboard('c');
      expect(screen.getByText('2 of 2 confirmed')).toBeDefined();
    },
  );

  it.each([
    {
      game: 'pokemon',
      name: 'Flareon (Promo)',
      setName: 'SM Black Star Promos',
    },
    { game: 'pokemon_cn', name: 'Flareon (Promo)', setName: 'Ordinary Set' },
    { game: 'pokemon_cn', name: 'Flareon', setName: 'Scarlet & Violet Promos' },
    {
      game: 'pokemon_cn',
      name: 'Flareon (Promo)',
      setName: 'Scarlet & Violet Promos',
    },
  ])(
    'requires a second C press for $game $name in $setName',
    async ({ game, name, setName }) => {
      // arrange
      const user = userEvent.setup();
      const games = WARNING_GAMES;
      const promo = card('flareon-promo', {
        game,
        name,
        set_code: 'PR-SM',
        set_name: setName,
        collector_number: 'SM186',
        available_finishes: ['normal'],
      });
      mockSuggestionLookup([promo]);
      renderReview(
        {
          ...scan([row({ suggestions: [{ card: promo, score: 0.98 }] })]),
          game,
        },
        { games },
      );

      // act / assert
      await user.keyboard('c');
      const dialog = await screen.findByRole('dialog', {
        name: 'Confirm special printing',
      });
      expect(within(dialog).getByText('promo')).toBeDefined();
      expect(screen.getByText('0 of 1 confirmed')).toBeDefined();
      await user.keyboard('c');
      await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
      expect(screen.getByText('1 of 1 confirmed')).toBeDefined();
    },
  );

  it('clears the warning when changing printing or row and guards alternative printings', async () => {
    // arrange
    const user = userEvent.setup();
    const games = WARNING_GAMES;
    const special = card('cosmos', {
      game: 'pokemon',
      name: 'Abra (Cosmos Holo)',
      available_finishes: ['holofoil'],
    });
    const alternative = {
      ...special,
      external_id: 'cracked',
      name: 'Abra (Cracked Ice Holo)',
    };
    mockSuggestionLookup([special, alternative]);
    renderReview(
      {
        ...scan([
          row({ suggestions: [{ card: special, score: 0.98 }] }),
          row({
            scan_position: 2,
            filename: '002.jpg',
            suggestions: [{ card: special, score: 0.97 }],
          }),
        ]),
        game: 'pokemon',
        finish: 'holofoil',
      },
      { games },
    );
    await within(screen.getByLabelText('Printings')).findByRole('button', {
      name: /Cracked Ice Holo/,
    });

    // act / assert
    await user.keyboard('cl');
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    await user.keyboard('c');
    expect(
      within(await screen.findByRole('dialog')).getByText(
        'Abra (Cracked Ice Holo)',
      ),
    ).toBeDefined();
    expect(screen.getByText('0 of 2 confirmed')).toBeDefined();
    await user.keyboard('j');
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    await user.keyboard('kc');
    expect(
      within(await screen.findByRole('dialog')).getByText(
        'Abra (Cracked Ice Holo)',
      ),
    ).toBeDefined();
    expect(screen.getByText('0 of 2 confirmed')).toBeDefined();
    await user.keyboard('c');
    expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
  });

  it('warns for a Japanese Quick Ball Pattern chosen through manual search and confirms by button', async () => {
    // arrange
    const user = userEvent.setup();
    const games = WARNING_GAMES;
    const special = card('quick-ball-pattern', {
      game: 'pokemon_jp',
      name: 'Bisharp (Quick Ball Pattern)',
      available_finishes: ['holofoil'],
    });
    mockSuggestionLookup([special]);
    vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
      cards: [special],
      next_continuation: null,
    });
    renderReview(
      {
        ...scan([
          row({ suggestions: [], needs_review: true, status: 'needs_review' }),
        ]),
        game: 'pokemon_jp',
        finish: 'holofoil',
      },
      { games },
    );
    // act / assert
    await user.type(
      screen.getByRole('textbox', { name: 'Search catalog cards' }),
      'Bisharp',
    );
    const result = await within(
      await screen.findByLabelText('Catalog results'),
    ).findByRole('button', { name: /Bisharp/ });
    await user.click(result);
    await user.click(screen.getByRole('button', { name: 'Confirm match' }));
    const dialog = await screen.findByRole('dialog', {
      name: 'Confirm special printing',
    });
    expect(within(dialog).getByText('quick ball')).toBeDefined();
    expect(screen.getByText('0 of 1 confirmed')).toBeDefined();
    await user.click(within(dialog).getByRole('button', { name: 'Cancel' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(screen.getByText('0 of 1 confirmed')).toBeDefined();
    await user.click(screen.getByRole('button', { name: 'Confirm match' }));
    await user.click(
      within(await screen.findByRole('dialog')).getByRole('button', {
        name: 'Confirm special printing',
      }),
    );
    expect(screen.getByText('1 of 1 confirmed')).toBeDefined();
  });

  it('loads the exact suggestion and displays catalog metadata and configured regions', async () => {
    const { getCard, findAlternatives } = mockSuggestionLookup();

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
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledWith({
      game: 'mtg',
      external_id: firstCard.external_id,
      finish: 'normal',
    });
  });

  it.each([
    { supportedIndices: [1, 2], expectedIndex: 1 },
    { supportedIndices: [2], expectedIndex: 2 },
    { supportedIndices: [], expectedIndex: 0 },
  ])(
    'loadSuggestedProductShouldSelectSuggestion$expectedIndexWhenSupportedIndicesAre$supportedIndices',
    async ({ supportedIndices, expectedIndex }) => {
      // arrange
      const user = userEvent.setup();
      const cards = [firstCard, secondCard, thirdCard].map(
        (candidate, index) => ({
          ...candidate,
          available_finishes: supportedIndices.includes(index)
            ? ['normal']
            : ['foil'],
        }),
      );
      const { getCard, findAlternatives } = mockSuggestionLookup();
      findAlternatives.mockImplementation(async ({ external_id }) => ({
        cards: cards.filter(
          (candidate) => candidate.external_id === external_id,
        ),
        next_continuation: null,
      }));

      // act
      renderReview(
        scan([
          row({
            suggestions: [cards[2], cards[0], cards[1]].map((candidate) => ({
              card: candidate,
              score: 1 - cards.indexOf(candidate) * 0.1,
            })),
          }),
          row({ scan_position: 2, filename: '002.jpg' }),
        ]),
      );

      // assert
      await waitFor(() =>
        expect(findAlternatives).toHaveBeenCalledWith({
          game: 'mtg',
          external_id: cards[expectedIndex].external_id,
          finish: 'normal',
        }),
      );
      expect(
        screen.getByText(`Suggestion ${expectedIndex + 1} of 3`),
      ).toBeDefined();
      expect(
        screen.getByRole('button', { name: 'Confirm match' }),
      ).toHaveProperty('disabled', supportedIndices.length === 0);

      await user.click(
        within(screen.getByLabelText('Identifier suggestions')).getByRole(
          'button',
          { name: /2X2.*#117/ },
        ),
      );
      await waitFor(() =>
        expect(
          screen.getByRole('button', { name: 'Confirm match' }),
        ).toHaveProperty('disabled', true),
      );
      await user.keyboard('jk');
      expect(screen.getByText('Suggestion 1 of 3')).toBeDefined();
      expect(screen.getByText('Normal unavailable')).toBeDefined();
      expect(getCard).not.toHaveBeenCalled();
    },
  );

  it('loadRowShouldAllowReviewWhilePrintingsArePending', async () => {
    // arrange
    const user = userEvent.setup();
    const ineligibleCard = { ...firstCard, available_finishes: ['foil'] };
    let resolveAlternatives!: (response: FindCardAlternativesResponse) => void;
    const pendingAlternatives = new Promise<FindCardAlternativesResponse>(
      (resolve) => {
        resolveAlternatives = resolve;
      },
    );
    const { getCard, findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockImplementation(async ({ external_id }) =>
      external_id === firstCard.external_id
        ? { cards: [ineligibleCard], next_continuation: null }
        : pendingAlternatives,
    );
    renderReview(
      scan([
        row({
          suggestions: [ineligibleCard, secondCard, thirdCard].map(
            (candidate, index) => ({
              card: candidate,
              score: 1 - index * 0.1,
            }),
          ),
        }),
        row({
          scan_position: 2,
          filename: '002.jpg',
          suggestions: [{ card: firstCard, score: 0.9 }],
        }),
      ]),
    );

    // assert
    expect(screen.getByText('Suggestion 2 of 3')).toBeDefined();
    const loadingIndicator = screen.getByRole('status', {
      name: 'Loading printings',
    });
    expect(
      screen
        .getByText('Other printings')
        .parentElement?.contains(loadingIndicator),
    ).toBe(true);
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);
    expect(
      screen.getByRole('textbox', { name: 'Search catalog cards' }),
    ).toHaveProperty('disabled', false);
    for (const button of within(
      screen.getByLabelText('Identifier suggestions'),
    ).getAllByRole('button')) {
      expect(button).toHaveProperty('disabled', false);
    }

    // act
    await user.keyboard('n');
    expect(screen.getByText('Suggestion 3 of 3')).toBeDefined();
    await user.keyboard('Nc');
    expect(screen.getByText('Card 2 of 2')).toBeDefined();
    await act(async () =>
      resolveAlternatives({
        cards: [secondCard, thirdCard],
        next_continuation: null,
      }),
    );

    // assert
    expect(screen.getByText('Card 2 of 2')).toBeDefined();
    expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
    await user.keyboard('k');
    expect(screen.getByText('Suggestion 2 of 3')).toBeDefined();
    expect(loadingIndicator.isConnected).toBe(true);
    expect(loadingIndicator.style.visibility).toBe('hidden');
    expect(
      screen.queryByRole('status', { name: 'Loading printings' }),
    ).toBeNull();
    expect(
      screen.getByRole('button', { name: 'Match confirmed' }),
    ).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /M11.*#149/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledTimes(4);
  });

  it('keeps an exact suggestion selected when no suggestion supports the scan finish', async () => {
    const user = userEvent.setup();
    const ineligibleCard = card('product-1', { available_finishes: ['foil'] });
    mockSuggestionLookup([secondCard]);

    renderReview(
      scan([row({ suggestions: [{ card: ineligibleCard, score: 0.98 }] })]),
    );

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
    const { getCard, findAlternatives } = mockSuggestionLookup();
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
              card: candidate,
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
    expect(getCard).not.toHaveBeenCalled();
    await waitFor(() =>
      expect(
        screen.getByRole('button', { name: 'Confirm match' }),
      ).toHaveProperty('disabled', false),
    );
  });

  it.each([
    { supportedIndices: [1, 3], expectedIndices: [3, 1, 3, 1] },
    { supportedIndices: [1], expectedIndices: [1, 1, 1, 1] },
    { supportedIndices: [], expectedIndices: [0, 0, 0, 0] },
  ])(
    'moveSuggestionShouldCycleOnlyEligibleSuggestionsWhenSupportedIndicesAre$supportedIndices',
    async ({ supportedIndices, expectedIndices }) => {
      // arrange
      const user = userEvent.setup();
      const cards = Array.from({ length: 5 }, (_, index) =>
        card(`product-${index + 1}`, {
          collector_number: `${index + 1}`,
          available_finishes: supportedIndices.includes(index)
            ? ['normal']
            : ['foil'],
        }),
      );
      const { getCard, findAlternatives } = mockSuggestionLookup();
      findAlternatives.mockImplementation(async ({ external_id }) => ({
        cards: cards.filter(
          (candidate) => candidate.external_id === external_id,
        ),
        next_continuation: null,
      }));
      renderReview(
        scan([
          row({
            suggestions: [...cards].reverse().map((candidate) => ({
              card: candidate,
              score: 1 - cards.indexOf(candidate) * 0.1,
            })),
          }),
        ]),
      );
      await screen.findByText(
        supportedIndices.length === 0
          ? 'Normal unavailable'
          : 'Normal available',
      );
      if (supportedIndices.length === 1) {
        await user.keyboard('c');
      }

      // act
      for (const [index, shortcut] of ['n', 'n', 'N', 'N'].entries()) {
        await user.keyboard(shortcut);

        // assert
        expect(
          screen.getByText(`Suggestion ${expectedIndices[index] + 1} of 5`),
        ).toBeDefined();
        if (supportedIndices.length === 1) {
          expect(screen.getByText('1 of 1 confirmed')).toBeDefined();
        }
      }
      expect(findAlternatives).toHaveBeenCalledTimes(5);
      expect(getCard).not.toHaveBeenCalled();
    },
  );

  it('chooseSuggestionShouldKeepItsHighlightWhileBrowsingPrintingsAndRestoreItsExactProduct', async () => {
    // arrange
    const user = userEvent.setup();
    const { getCard, findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockImplementation(async ({ external_id }) => ({
      cards: external_id === firstCard.external_id ? [firstCard] : [thirdCard],
      next_continuation: null,
    }));
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            card: candidate,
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
    expect(getCard).not.toHaveBeenCalled();
  });

  it('loadRowShouldAllowSwitchingSuggestionsAfterPrintingLookupFails', async () => {
    // arrange
    const user = userEvent.setup();
    const { getCard, findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockRejectedValueOnce(
      new Error('Printing lookup unavailable'),
    );
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            card: candidate,
            score: 1 - index * 0.1,
          })),
        }),
      ]),
    );
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      'Printing lookup unavailable',
    );
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);

    // act
    await user.keyboard('n');
    expect(screen.queryByRole('alert')).toBeNull();
    await user.keyboard('N');

    // assert
    expect(screen.getByRole('alert').textContent).toBe(
      'Printing lookup unavailable',
    );
    expect(
      screen.queryByRole('button', { name: 'Retry loading card' }),
    ).toBeNull();
    expect(screen.getByText('Suggestion 1 of 2')).toBeDefined();
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledTimes(2);
  });

  it('loadMoreProductsShouldCacheResponsesForTheirSuggestionWhileSwitching', async () => {
    // arrange
    const user = userEvent.setup();
    let resolveAlternatives!: (response: FindCardAlternativesResponse) => void;
    const pendingAlternatives = new Promise<FindCardAlternativesResponse>(
      (resolve) => {
        resolveAlternatives = resolve;
      },
    );
    const cards = [firstCard, secondCard, thirdCard];
    const { getCard, findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockImplementation(
      async ({ external_id, continuation }) =>
        continuation
          ? pendingAlternatives
          : {
              cards: cards.filter(
                (candidate) => candidate.external_id === external_id,
              ),
              next_continuation:
                external_id === firstCard.external_id ? 'next-printings' : null,
            },
    );
    renderReview(
      scan([
        row({
          suggestions: cards.map((candidate, index) => ({
            card: candidate,
            score: 1 - index * 0.1,
          })),
        }),
      ]),
    );
    await user.click(
      await screen.findByRole('button', { name: 'Load more printings' }),
    );

    // act
    await user.keyboard('n');
    await act(async () =>
      resolveAlternatives({ cards: [thirdCard], next_continuation: null }),
    );

    // assert
    const printings = within(screen.getByLabelText('Printings'));
    expect(screen.getByText('Suggestion 2 of 3')).toBeDefined();
    expect(
      printings
        .getByRole('button', { name: /M11.*#149/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    expect(printings.queryByRole('button', { name: /STA.*#42/ })).toBeNull();
    await user.keyboard('N');
    expect(screen.getByText('Suggestion 1 of 3')).toBeDefined();
    expect(printings.getByRole('button', { name: /STA.*#42/ })).toBeDefined();
    expect(
      screen.queryByRole('button', { name: 'Load more printings' }),
    ).toBeNull();
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledTimes(4);
    expect(findAlternatives).toHaveBeenLastCalledWith({
      game: 'mtg',
      external_id: firstCard.external_id,
      finish: 'normal',
      continuation: 'next-printings',
    });
  });

  it('loadRowShouldCacheBackgroundLoadsWhenNavigatingAwayAndBack', async () => {
    // arrange
    const user = userEvent.setup();
    let resolveAlternatives!: (response: FindCardAlternativesResponse) => void;
    const pendingAlternatives = new Promise<FindCardAlternativesResponse>(
      (resolve) => {
        resolveAlternatives = resolve;
      },
    );
    const cards = [firstCard, secondCard, thirdCard];
    const { getCard, findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockImplementation(async ({ external_id }) =>
      external_id === secondCard.external_id
        ? pendingAlternatives
        : {
            cards: cards.filter(
              (candidate) => candidate.external_id === external_id,
            ),
            next_continuation: null,
          },
    );
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            card: candidate,
            score: 1 - index * 0.1,
          })),
        }),
        row({
          scan_position: 2,
          filename: '002.jpg',
          suggestions: [
            {
              card: thirdCard,
              score: 1,
            },
          ],
        }),
      ]),
    );
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledTimes(2);

    // act
    await user.keyboard('j');
    await screen.findByText('Normal available');
    await act(async () =>
      resolveAlternatives({
        cards: [secondCard, thirdCard],
        next_continuation: null,
      }),
    );

    // assert
    expect(screen.getByText('Card 2 of 2')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    await user.keyboard('knl');
    expect(screen.getByText('Suggestion 2 of 2')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings'))
        .getByRole('button', { name: /STA.*#42/ })
        .getAttribute('aria-pressed'),
    ).toBe('true');
    await user.keyboard('jk');
    expect(screen.getByText('Suggestion 2 of 2')).toBeDefined();
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledTimes(3);
  });

  it('moveSuggestionShouldPauseShortcutsWhenEditingOrUsingModifiers', async () => {
    // arrange
    const user = userEvent.setup();
    const { getCard } = mockSuggestionLookup();
    renderReview(
      scan([
        row({
          suggestions: [firstCard, secondCard].map((candidate, index) => ({
            card: candidate,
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
    expect(getCard).not.toHaveBeenCalled();
  });

  it.each([0, 1])(
    'moveSuggestionShouldDoNothingWhenSuggestionCountIs%d',
    async (count) => {
      // arrange
      const user = userEvent.setup();
      const { getCard } = mockSuggestionLookup();
      renderReview(
        scan([row({ suggestions: row().suggestions.slice(0, count) })]),
      );

      // act
      await user.keyboard('nN');

      // assert
      expect(getCard).not.toHaveBeenCalled();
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
    mockSuggestionLookup([firstCard, secondCard], 'alternative-next');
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
    mockSuggestionLookup([firstCard, secondCard], 'invalid-continuation');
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

  it('loadRowShouldKeepEmbeddedSuggestionConfirmableWhenPrintingLookupFails', async () => {
    // arrange
    const user = userEvent.setup();
    const { getCard, findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockRejectedValueOnce(
      new Error('catalog is temporarily unavailable'),
    );
    renderReview(scan([row()]));
    expect(
      await screen.findByText('catalog is temporarily unavailable'),
    ).toBeDefined();
    expect(
      screen.getByRole('button', { name: 'Confirm match' }),
    ).toHaveProperty('disabled', false);

    // act
    await user.keyboard('c');

    // assert
    expect(screen.getByRole('alert').textContent).toBe(
      'catalog is temporarily unavailable',
    );
    expect(screen.queryByRole('button', { name: /Retry/ })).toBeNull();
    expect(screen.getByText('1 of 1 confirmed')).toBeDefined();
    expect(getCard).not.toHaveBeenCalled();
    expect(findAlternatives).toHaveBeenCalledTimes(1);
  });

  it('clears search results when the selected row changes', async () => {
    const user = userEvent.setup();
    mockSuggestionLookup();
    vi.spyOn(apiClient, 'searchCards').mockResolvedValue({
      cards: [thirdCard],
      next_continuation: null,
    });

    renderReview(scan([row(), row({ scan_position: 2, filename: '002.jpg' })]));
    await screen.findByText('Normal available');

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

  it('searchShouldIgnoreResultsForAPreviouslySelectedRow', async () => {
    // arrange
    const user = userEvent.setup();
    mockSuggestionLookup();
    let resolveSearch!: (response: {
      cards: CatalogCard[];
      next_continuation: null;
    }) => void;
    const searchCards = vi.spyOn(apiClient, 'searchCards').mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveSearch = resolve;
        }),
    );
    renderReview(scan([row(), row({ scan_position: 2, filename: '002.jpg' })]));
    await user.type(
      screen.getByRole('textbox', { name: 'Search catalog cards' }),
      'Archive',
    );
    await waitFor(() => expect(searchCards).toHaveBeenCalledTimes(1));

    // act
    await user.click(screen.getByRole('button', { name: 'Next scan card' }));
    await act(async () =>
      resolveSearch({ cards: [thirdCard], next_continuation: null }),
    );

    // assert
    expect(screen.getByText('Card 2 of 2')).toBeDefined();
    expect(screen.queryByLabelText('Catalog results')).toBeNull();
    expect(screen.queryByText('Searching catalog…')).toBeNull();
  });

  it('deleteRowShouldIgnorePendingPrintingResultsForTheDeletedRow', async () => {
    // arrange
    const user = userEvent.setup();
    let resolvePrintings!: (response: FindCardAlternativesResponse) => void;
    const { findAlternatives } = mockSuggestionLookup();
    findAlternatives.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolvePrintings = resolve;
        }),
    );
    const { onDeleteRow } = renderReview(
      scan([row(), row({ scan_position: 2, filename: '002.jpg' })]),
    );

    // act
    await user.click(screen.getByRole('button', { name: 'Delete card' }));
    await waitFor(() => expect(onDeleteRow).toHaveBeenCalledWith(1));
    await act(async () =>
      resolvePrintings({ cards: [thirdCard], next_continuation: null }),
    );

    // assert
    expect(screen.getByText('Card 1 of 1')).toBeDefined();
    expect(screen.getByAltText('Scanned 002.jpg')).toBeDefined();
    expect(
      within(screen.getByLabelText('Printings')).queryByRole('button', {
        name: /STA.*#42/,
      }),
    ).toBeNull();
    expect(screen.getByText('0 of 1 confirmed')).toBeDefined();
  });

  it('shows a missing-image state and uses game-configured image regions', async () => {
    const noImage = card('product-1', {
      image_urls: { small: null, normal: null },
    });
    mockSuggestionLookup([noImage]);
    const games: Game[] = [
      {
        ...REGISTERED_GAMES[0],
        scan_confirmation_name_keywords: [],
        scan_confirmation_set_keywords: [],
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

    renderReview(
      scan([row({ suggestions: [{ card: noImage, score: 0.98 }] })]),
      { games },
    );

    expect(
      await screen.findByRole('img', {
        name: 'Lightning Bolt reference unavailable',
      }),
    ).toBeDefined();
    expect(screen.getByText('Your scan · Collector number')).toBeDefined();
    expect(screen.getByText('Reference · Collector number')).toBeDefined();
    expect(screen.queryByText('Your scan · Set code')).toBeNull();
  });

  it('confirms the scan with Shift+C only after every row is confirmed', async () => {
    // arrange
    const user = userEvent.setup();
    mockSuggestionLookup();
    const { onConfirmScan } = renderReview(
      scan([row(), row({ scan_position: 2, filename: '002.jpg' })]),
    );

    // act / assert
    await user.keyboard('{Shift>}c{/Shift}');
    expect(onConfirmScan).not.toHaveBeenCalled();
    expect(screen.getByText('0 of 2 confirmed')).toBeDefined();
    await user.keyboard('c');
    await user.keyboard('{Shift>}c{/Shift}');
    expect(onConfirmScan).not.toHaveBeenCalled();
    expect(screen.getByText('1 of 2 confirmed')).toBeDefined();
    await user.keyboard('c');
    await user.keyboard('{Shift>}c{/Shift}');
    expect(onConfirmScan).toHaveBeenCalledExactlyOnceWith([
      { scan_position: 1, external_id: firstCard.external_id },
      { scan_position: 2, external_id: firstCard.external_id },
    ]);
  });

  it('ignores Shift+C while editing or confirming and ignores repeated or unshifted C', async () => {
    // arrange
    const user = userEvent.setup();
    mockSuggestionLookup();
    let completeConfirmation!: () => void;
    const onConfirmScan = vi.fn().mockImplementation(
      () =>
        new Promise<void>((resolve) => {
          completeConfirmation = resolve;
        }),
    );
    renderReview(scan([row()]), { onConfirmScan });
    await user.keyboard('c');

    // act / assert
    fireEvent.keyDown(window, { key: 'C', shiftKey: true, repeat: true });
    fireEvent.keyDown(window, { key: 'C', shiftKey: false });
    expect(onConfirmScan).not.toHaveBeenCalled();
    await user.click(
      screen.getByRole('textbox', { name: 'Search catalog cards' }),
    );
    await user.keyboard('{Shift>}c{/Shift}');
    expect(onConfirmScan).not.toHaveBeenCalled();
    await user.keyboard('{Escape}');
    await user.keyboard('{Shift>}c{/Shift}');
    expect(onConfirmScan).toHaveBeenCalledTimes(1);
    await user.keyboard('{Shift>}c{/Shift}');
    expect(onConfirmScan).toHaveBeenCalledTimes(1);
    await act(async () => completeConfirmation());
  });

  it('does not confirm an empty scan with Shift+C', async () => {
    // arrange
    const user = userEvent.setup();
    const { onConfirmScan } = renderReview(scan([]));

    // act
    await user.keyboard('{Shift>}c{/Shift}');

    // assert
    expect(onConfirmScan).not.toHaveBeenCalled();
  });

  it('submits the catalog identity and metadata for every confirmed row', async () => {
    const user = userEvent.setup();
    const secondRow = row({
      scan_position: 2,
      filename: '002.jpg',
      suggestions: [
        {
          card: secondCard,
          score: 0.7,
        },
      ],
    });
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
    renderReview(scan([secondRow, row()]), { onConfirmScan });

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
