import {
  render,
  screen,
  cleanup,
  act,
  within,
  fireEvent,
} from '@testing-library/react';
import { MantineProvider } from '@mantine/core';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { ReportsPage } from './ReportsPage';
import { GamesProvider } from '../GamesProvider';
import * as clientModule from '../api/client';
import type {
  Game,
  ReportGame,
  Report,
  ReportResponse,
  ReportTotals,
} from '../api/client';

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
    scan_review_image_regions: [],
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'foil', display_name: 'Foil' },
      { id: 'etched', display_name: 'Etched' },
    ],
  },
];

const POKEMON_CN_GAME: Game = {
  id: 'pokemon_cn',
  display_name: 'Pokémon (CN)',
  language: 'zh-Hans',
  scanning_enabled: false,
  csv_import_enabled: false,
  sifting_enabled: false,
  default_sift_price_threshold: null,
  default_finish_id: 'normal',
  finishes: [
    { id: 'normal', display_name: 'Normal' },
    { id: 'holofoil', display_name: 'Holofoil' },
  ],
  scan_confirmation_name_keywords: [],
  scan_confirmation_set_keywords: [],
  scan_review_image_regions: [],
};

const baseTotals: ReportTotals = {
  inventory_value: '2894.35',
  in_stock_units: 9412,
  sku_count: 6120,
  reserved_units: 14,
  sold_units: 862,
  revenue_to_date: '1204.50',
  unpriced_units: 3,
};

const baseGameReport: ReportGame = {
  game: 'mtg',
  unique_card_names: 5800,
  totals: baseTotals,
  top_hits: [],
  top_sets: [
    { set_code: 'cmr', set_name: 'Commander Legends', in_stock_units: 11 },
    {
      set_code: 'sta',
      set_name: 'Strixhaven Mystical Archive',
      in_stock_units: 8,
    },
    { set_code: 'a25', set_name: 'Masters 25', in_stock_units: 5 },
  ],
  aging_bands: [
    { label: '0-30 days', in_stock_units: 22 },
    { label: '31-90 days', in_stock_units: 35 },
    { label: '91-180 days', in_stock_units: 25 },
    { label: '180+ days', in_stock_units: 12 },
  ],
  price_buckets: [
    {
      label: 'Under $0.50',
      in_stock_units: 38,
      sold_units: 2,
      sell_through_percentage: '4.00',
    },
    {
      label: '$0.50–under $1',
      in_stock_units: 24,
      sold_units: 0,
      sell_through_percentage: '0.00',
    },
    {
      label: '$1–under $2',
      in_stock_units: 15,
      sold_units: 2,
      sell_through_percentage: '11.76',
    },
    {
      label: '$2–under $5',
      in_stock_units: 9,
      sold_units: 1,
      sell_through_percentage: '10.00',
    },
    {
      label: '$5–under $10',
      in_stock_units: 5,
      sold_units: 2,
      sell_through_percentage: '28.57',
    },
    {
      label: '$10+',
      in_stock_units: 3,
      sold_units: 1,
      sell_through_percentage: '25.00',
    },
  ],
};

const baseReport: ReportResponse = {
  generated_at: Math.floor(Date.now() / 1000) - 3600,
  stale: false,
  generation: {
    status: 'succeeded',
    error: null,
    started_at: Math.floor(Date.now() / 1000) - 3700,
    finished_at: Math.floor(Date.now() / 1000) - 3600,
  },
  report: {
    sell_through_month: '2026-12',
    totals: baseTotals,
    revenue_by_month: [
      { month: '2026-03', revenue: '124.50', order_count: 8 },
      { month: '2026-04', revenue: '287.00', order_count: 15 },
      { month: '2026-05', revenue: '195.75', order_count: 12 },
    ],
    intake_vs_sales_by_month: [
      { month: '2026-06', added_units: 12, sold_units: 3 },
      { month: '2026-07', added_units: 8, sold_units: 5 },
    ],
    games: [baseGameReport],
  },
};

function reportWithOverrides(
  gameOverrides: Partial<ReportGame> = {},
  reportOverrides: Partial<Report> = {},
): ReportResponse {
  return {
    ...baseReport,
    report: {
      ...baseReport.report,
      ...reportOverrides,
      games: baseReport.report.games.map((game) => ({
        ...game,
        ...gameOverrides,
      })),
    },
  };
}

function renderReportsPage(games?: Game[]) {
  return render(
    <MantineProvider>
      <GamesProvider initialGames={games ?? REGISTERED_GAMES}>
        <MemoryRouter initialEntries={['/reports']}>
          <Routes>
            <Route path="/reports" element={<ReportsPage />} />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('ReportsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.useFakeTimers();
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  it('shouldRenderSummaryStripAndDataAsOfStamp', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
      ...baseReport,
    });

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText(/Data as of/)).toBeDefined();
    expect(
      screen.getByRole('region', { name: 'Inventory summary' }),
    ).toBeDefined();
    const inventoryValue = screen.getByRole('group', {
      name: 'In-stock inventory value',
    });
    expect(within(inventoryValue).getByText('$2,894.35')).toBeDefined();
    expect(screen.getByText('9,412 in stock')).toBeDefined();
    expect(screen.getByText('6,120 SKUs')).toBeDefined();
    expect(screen.getByText('14 reserved')).toBeDefined();
    expect(
      screen.getByRole('group', { name: 'Paid order revenue' }),
    ).toBeDefined();
    expect(screen.getByText('862 units sold to date')).toBeDefined();
    expect(screen.getAllByText('$1,204.50')).toHaveLength(2);
    expect(
      screen.getByText('3 unpriced units excluded from value'),
    ).toBeDefined();
  });

  it('shouldHideUnpricedItemWhenZero', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides(
        {},
        {
          totals: { ...baseReport.report.totals, unpriced_units: 0 },
        },
      ),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.queryByText(/unpriced units excluded/)).toBeNull();
  });

  it('shouldShowSkeletonsOnFirstVisit', async () => {
    const getReportMock = vi
      .spyOn(clientModule.apiClient, 'getReport')
      .mockRejectedValue(new Error('Not Found'));
    const createReportMock = vi
      .spyOn(clientModule.apiClient, 'createReport')
      .mockResolvedValue(undefined);

    renderReportsPage();
    await act(async () => {});

    expect(createReportMock).toHaveBeenCalled();
    expect(screen.getByLabelText('Loading report')).toBeDefined();
    expect(screen.queryByText(/Data as of/)).toBeNull();
    expect(screen.queryByText('No report data yet.')).toBeNull();

    getReportMock.mockResolvedValue({ ...baseReport });

    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });

    expect(screen.getByText(/Data as of/)).toBeDefined();
    expect(screen.getAllByText('$2,894.35')).toHaveLength(2);
  });

  it('shouldTriggerRegenerationWhenStale', async () => {
    const getReportMock = vi
      .spyOn(clientModule.apiClient, 'getReport')
      .mockResolvedValue({ ...baseReport, stale: true });
    const createReportMock = vi
      .spyOn(clientModule.apiClient, 'createReport')
      .mockResolvedValue(undefined);

    renderReportsPage();
    await act(async () => {});

    expect(createReportMock).toHaveBeenCalled();
    expect(screen.getByText(/Data as of/)).toBeDefined();
    expect(screen.getByLabelText('Refreshing')).toBeDefined();

    getReportMock.mockResolvedValue({ ...baseReport, stale: false });

    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });

    expect(screen.queryByLabelText('Refreshing')).toBeNull();
  });

  it('shouldRenderGameTabsAndTopSetsList', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
      ...baseReport,
    });

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByRole('tablist', { name: 'Report game' })).toBeDefined();
    expect(
      screen.getByRole('tab', { name: 'Magic: The Gathering' }),
    ).toBeDefined();
    const gameSummary = screen.getByRole('region', {
      name: 'Magic: The Gathering inventory summary',
    });
    const summary = within(gameSummary);
    expect(
      summary
        .getAllByRole('group')
        .map((group) => group.getAttribute('aria-label')),
    ).toEqual(['Inventory value', 'Unique card names', 'Paid revenue']);
    expect(
      within(summary.getByRole('group', { name: 'Inventory value' })).getByText(
        '$2,894.35',
      ),
    ).toBeDefined();
    const uniqueCardNames = summary.getByRole('group', {
      name: 'Unique card names',
    });
    expect(within(uniqueCardNames).getByText('5,800')).toBeDefined();
    expect(
      within(uniqueCardNames).getByText('9,412 units in stock'),
    ).toBeDefined();
    const paidRevenue = summary.getByRole('group', { name: 'Paid revenue' });
    expect(within(paidRevenue).getByText('$1,204.50')).toBeDefined();
    expect(within(paidRevenue).getByText('862 units sold')).toBeDefined();
    expect(screen.getByText('Largest sets in stock')).toBeDefined();
    expect(screen.queryByText('No sets with cards in stock.')).toBeNull();
  });

  it('reportsPageShouldRenderEmptyBreakdownWhenGameReportIsMissing', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
      ...baseReport,
      report: { ...baseReport.report, games: [baseGameReport] },
    });

    renderReportsPage([POKEMON_CN_GAME]);
    await act(async () => {});

    expect(screen.getByRole('tab', { name: 'Pokémon (CN)' })).toBeDefined();
    const summary = screen.getByRole('region', {
      name: 'Pokémon (CN) inventory summary',
    });
    expect(within(summary).getAllByText('$0.00')).toHaveLength(2);
    expect(within(summary).getByText('0 units in stock')).toBeDefined();
    expect(within(summary).getByText('0 units sold')).toBeDefined();
    expect(screen.getByText('No priced cards in stock.')).toBeDefined();
    expect(screen.getByText('No sets with cards in stock.')).toBeDefined();
    expect(screen.getByText('No cards in stock.')).toBeDefined();
    expect(screen.getByText('No priced inventory data.')).toBeDefined();
  });

  it('shouldShowTopSetsEmptyMessageWhenEmpty', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({ top_sets: [] }),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Largest sets in stock')).toBeDefined();
    expect(screen.getByText('No sets with cards in stock.')).toBeDefined();
  });

  it('renders last completed month sales and sell-through alongside current stock', async () => {
    // arrange
    vi.useRealTimers();
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({
        price_buckets: [
          {
            label: 'Under $0.50',
            in_stock_units: 0,
            sold_units: 3,
            sell_through_percentage: '100.00',
          },
          {
            label: '$0.50–under $1',
            in_stock_units: 24,
            sold_units: 0,
            sell_through_percentage: '0.00',
          },
          {
            label: '$1–under $2',
            in_stock_units: 5,
            sold_units: 0,
            sell_through_percentage: null,
          },
        ],
      }),
    );

    // act
    renderReportsPage();
    await act(async () => {});
    const table = screen.getByRole('table', {
      name: 'Stock and sell-through by price',
    });

    // assert
    expect(
      screen.getByText('December 2026 · Last completed month · Prices in NZD'),
    ).toBeDefined();
    expect(
      within(table)
        .getAllByRole('columnheader')
        .map((header) => header.textContent),
    ).toEqual(['Price tier', 'In stock now', 'Sold', 'Sell-through']);
    const rows = within(table).getAllByRole('row').slice(1);
    expect(
      rows.map((row) =>
        within(row)
          .getAllByRole('cell')
          .map((cell) => cell.textContent),
      ),
    ).toEqual([
      ['Under $0.50', '0', '3', '100.00%'],
      ['$0.50–under $1', '24', '0', '0.00%'],
      ['$1–under $2', '5', '0', '—'],
    ]);

    // act
    screen
      .getByRole('button', { name: 'How sell-through is calculated' })
      .focus();

    // assert
    expect(await screen.findByRole('tooltip')).toHaveProperty(
      'textContent',
      expect.stringContaining('opening inventory plus cards added'),
    );
  });

  it('shouldShowPriceBucketsEmptyMessageWhenEmpty', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({ price_buckets: [] }),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Stock and sell-through by price')).toBeDefined();
    expect(screen.getByText('No priced inventory data.')).toBeDefined();
  });

  it('shows the selected game stock and sales for the same completed month', async () => {
    // arrange
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
      ...baseReport,
      report: {
        ...baseReport.report,
        games: [
          baseGameReport,
          {
            ...baseGameReport,
            game: 'pokemon_cn',
            price_buckets: [
              {
                label: '$10+',
                in_stock_units: 77,
                sold_units: 4,
                sell_through_percentage: '25.00',
              },
            ],
          },
        ],
      },
    });
    renderReportsPage([...REGISTERED_GAMES, POKEMON_CN_GAME]);
    await act(async () => {});

    // act
    await act(async () => {
      fireEvent.click(screen.getByRole('tab', { name: 'Pokémon (CN)' }));
    });

    // assert
    const table = screen.getByRole('table', {
      name: 'Stock and sell-through by price',
    });
    expect(within(table).getByText('77')).toBeDefined();
    expect(within(table).getByText('4')).toBeDefined();
    expect(within(table).getByText('25.00%')).toBeDefined();
  });

  it('shouldRenderTopHitsTable', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({
        top_hits: [
          {
            sku_id: 'sku1#normal#NM',
            name: 'Ragavan, Nimble Pilferer',
            set_code: 'mh2',
            collector_number: '138',
            finish: 'normal',
            condition: 'NM',
            price: '95.00',
            in_stock_units: 1,
          },
          {
            sku_id: 'sku2#foil#LP',
            name: 'Doubling Season',
            set_code: 'bbd',
            collector_number: '195',
            finish: 'foil',
            condition: 'LP',
            price: '48.50',
            in_stock_units: 2,
          },
          {
            sku_id: 'sku3#etched#MP',
            name: 'Jeska, Thrice Reborn',
            set_code: 'cmr',
            collector_number: '186',
            finish: 'etched',
            condition: 'MP',
            price: '12.00',
            in_stock_units: 1,
          },
        ],
      }),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Highest-value cards')).toBeDefined();
    expect(screen.getByText('Ragavan, Nimble Pilferer')).toBeDefined();
    expect(
      screen
        .getByText('Ragavan, Nimble Pilferer')
        .closest('td')
        ?.getAttribute('data-field'),
    ).toBe('name');
    expect(screen.getByText('$95.00')).toBeDefined();
    expect(screen.getByText('Doubling Season')).toBeDefined();
    expect(screen.getByText('$48.50')).toBeDefined();
    expect(screen.getByText('Rank')).toBeDefined();
    expect(screen.getByText('Name')).toBeDefined();
    expect(screen.getByText('Set / no.')).toBeDefined();
    expect(screen.getByText('Finish')).toBeDefined();
    expect(screen.getByText('Condition')).toBeDefined();
    expect(screen.getByText('Unit price')).toBeDefined();
    expect(screen.getByText('NM')).toBeDefined();
    expect(screen.getByText('LP')).toBeDefined();
    expect(screen.getByText('MP')).toBeDefined();
    expect(screen.getByText('NM').style.fontWeight).toBe('');
    expect(screen.getByText('LP').style.fontWeight).toBe('');
    expect(screen.getByText('NM').style.color).toBe('');
    expect(screen.getByText('LP').style.color).toBe('');
    const rankCells = screen
      .getAllByRole('cell')
      .filter((cell) => cell.getAttribute('data-field') === 'rank');
    expect(rankCells.map((cell) => cell.textContent)).toEqual(['1', '2', '3']);
    expect(screen.getByText('MH2#138')).toBeDefined();
    expect(screen.getByText('BBD#195')).toBeDefined();
    expect(screen.getByText('CMR#186')).toBeDefined();
    expect(screen.getByText('Normal')).toBeDefined();
    expect(screen.getByText('Foil')).toBeDefined();
    expect(screen.getByText('Etched')).toBeDefined();
    expect(screen.getByText('Normal').style.fontWeight).toBe('');
    expect(screen.getByText('Normal').style.color).toBe('');
    expect(screen.getByText('Foil').style.fontWeight).toBe('');
    expect(screen.getByText('Foil').style.color).toBe('');
    const foilName = screen.getByText('Doubling Season');
    expect(foilName.style.fontWeight).toBe('700');
    expect(foilName.style.color).not.toBe('');
    const etchedName = screen.getByText('Jeska, Thrice Reborn');
    expect(etchedName.style.fontWeight).toBe('700');
    expect(etchedName.style.color).not.toBe('');
    expect(screen.getByText('Ragavan, Nimble Pilferer').style.fontWeight).toBe(
      '500',
    );
    const headers = screen
      .getAllByRole('columnheader')
      .map((header) => header.textContent);
    expect(headers.indexOf('Finish')).toBe(headers.indexOf('Set / no.') + 1);
    expect(headers.indexOf('Condition')).toBe(headers.indexOf('Finish') + 1);
  });

  it('uses the registry finish labels in game reports', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({
        top_hits: [
          {
            sku_id: 'sku2#foil#LP',
            name: 'Doubling Season',
            set_code: 'bbd',
            collector_number: '195',
            finish: 'foil',
            condition: 'LP',
            price: '48.50',
            in_stock_units: 2,
          },
        ],
      }),
    );
    const games: Game[] = [
      {
        id: 'mtg',
        display_name: 'Renamed Card Game',
        language: 'en',
        scanning_enabled: false,
        csv_import_enabled: false,
        sifting_enabled: true,
        default_sift_price_threshold: '0.30',
        default_finish_id: 'foil',
        scan_confirmation_name_keywords: [],
        scan_confirmation_set_keywords: [],
        scan_review_image_regions: [],
        finishes: [
          { id: 'foil', display_name: 'Reflective' },
          { id: 'normal', display_name: 'Standard' },
          { id: 'etched', display_name: 'Engraved' },
        ],
      },
    ];

    renderReportsPage(games);
    await act(async () => {});

    expect(
      screen.getByRole('tab', { name: 'Renamed Card Game' }),
    ).toBeDefined();
    expect(screen.getByText('Reflective').style.fontWeight).toBe('');
    expect(screen.getByText('Reflective').style.color).toBe('');
    expect(screen.getByText('Doubling Season').style.fontWeight).toBe('500');
    expect(screen.getByText('Doubling Season').style.color).toBe('');
  });

  it('shouldShowTopHitsEmptyMessageWhenEmpty', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({ top_hits: [] }),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Highest-value cards')).toBeDefined();
    expect(screen.getByText('No priced cards in stock.')).toBeDefined();
  });

  it('shouldRenderStockAgingChart', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({
        aging_bands: [
          { label: '0-30 days', in_stock_units: 22 },
          { label: '31-90 days', in_stock_units: 35 },
          { label: '91-180', in_stock_units: 25 },
          { label: '180+', in_stock_units: 12 },
        ],
      }),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Time in stock')).toBeDefined();
    expect(screen.getByText('94 in-stock units')).toBeDefined();
    expect(screen.getByText('12 (13%)')).toBeDefined();
    expect(screen.getByText('0-30 days')).toBeDefined();
    expect(screen.getByText('22 (23%)')).toBeDefined();
  });

  it('shouldShowStockAgingEmptyMessageWhenEmpty', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides({ aging_bands: [] }),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Time in stock')).toBeDefined();
    expect(screen.getByText('No cards in stock.')).toBeDefined();
  });

  it('shouldRenderRevenueByMonthChart', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides(
        {},
        {
          revenue_by_month: [
            { month: '2026-06', revenue: '342.20', order_count: 18 },
            { month: '2026-07', revenue: '156.80', order_count: 9 },
          ],
        },
      ),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Monthly revenue')).toBeDefined();
    expect(screen.queryByText('No paid orders yet.')).toBeNull();
  });

  it('shouldShowRevenueEmptyMessageWhenEmpty', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue(
      reportWithOverrides(
        {},
        {
          revenue_by_month: [],
        },
      ),
    );

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Monthly revenue')).toBeDefined();
    expect(screen.getByText('No paid orders yet.')).toBeDefined();
  });

  it('shouldRenderIntakeVsSalesChart', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
      ...baseReport,
      report: {
        ...baseReport.report,
        intake_vs_sales_by_month: [
          { month: '2026-06', added_units: 14, sold_units: 6 },
          { month: '2026-07', added_units: 9, sold_units: 3 },
        ],
      },
    });

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Monthly card movement')).toBeDefined();
    expect(screen.queryByText('No card movement yet.')).toBeNull();
  });

  it.each([{ intakeVsSales: [] }, { intakeVsSales: null }])(
    'shouldShowIntakeVsSalesEmptyMessageWhenEmptyOrMissing ($intakeVsSales)',
    async ({ intakeVsSales }) => {
      vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
        ...baseReport,
        report: {
          ...baseReport.report,
          intake_vs_sales_by_month: intakeVsSales,
        },
      });

      renderReportsPage();
      await act(async () => {});

      expect(screen.getByText('Monthly card movement')).toBeDefined();
      expect(screen.getByText('No card movement yet.')).toBeDefined();
    },
  );

  it('shouldShowGenerationError', async () => {
    vi.spyOn(clientModule.apiClient, 'getReport').mockResolvedValue({
      ...baseReport,
      generation: {
        status: 'failed',
        error: 'DynamoDB timeout',
        started_at: baseReport.generated_at - 100,
        finished_at: baseReport.generated_at,
      },
    });

    renderReportsPage();
    await act(async () => {});

    expect(screen.getByText('Report generation failed')).toBeDefined();
    expect(screen.getByText('DynamoDB timeout')).toBeDefined();
  });
});
