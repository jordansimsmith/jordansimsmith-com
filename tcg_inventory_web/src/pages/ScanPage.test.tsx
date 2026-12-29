import {
  cleanup,
  fireEvent,
  render,
  screen,
  within,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { Notifications } from '@mantine/notifications';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ScanPage } from './ScanPage';
import { GamesProvider } from '../GamesProvider';
import * as clientModule from '../api/client';
import * as uploaderModule from '../api/scan-uploader';
import type {
  CreateScanResponse,
  Game,
  ScanDetail,
  ScanRow,
  ScanSummary,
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

const scanFixtures: ScanSummary[] = [
  {
    scan_id: 'scan-reviewing',
    game: 'mtg',
    status: 'reviewing',
    condition: 'NM',
    finish: 'normal',
    row_count: 100,
    import_id: null,
    created_at: 1765420932,
  },
  {
    scan_id: 'scan-confirmed',
    game: 'mtg',
    status: 'confirmed',
    condition: 'LP',
    finish: 'foil',
    row_count: 48,
    import_id: 'import-7',
    created_at: 1764816132,
  },
];

function scanRow(overrides: Partial<ScanRow> = {}): ScanRow {
  return {
    scan_position: 1,
    filename: '001.jpg',
    size_bytes: 4,
    uploaded: false,
    status: null,
    needs_review: false,
    suggestions: [],
    source_url: null,
    ...overrides,
  };
}

function scanDetail(
  overrides: Partial<ScanSummary> & { rows?: ScanRow[] } = {},
): ScanDetail {
  const { rows = [scanRow()], ...summaryOverrides } = overrides;
  return {
    ...scanFixtures[0],
    scan_id: 'scan-created',
    status: 'uploading',
    row_count: 1,
    import_id: null,
    ...summaryOverrides,
    rows,
  };
}

function createScanResponse(): CreateScanResponse {
  return {
    scan_id: 'scan-created',
    rows: [
      {
        scan_position: 1,
        filename: '001.jpg',
        size_bytes: 4,
        uploaded: false,
        upload_url: 'fake://scan-created/000001',
        upload_headers: { 'Content-Type': 'image/jpeg' },
      },
    ],
  };
}

function renderScanPage(games?: Game[]) {
  return render(
    <MantineProvider>
      <Notifications />
      <GamesProvider initialGames={games ?? REGISTERED_GAMES}>
        <MemoryRouter initialEntries={['/scans']}>
          <Routes>
            <Route path="/scans" element={<ScanPage />} />
            <Route
              path="/scans/:scanId"
              element={<div>Scan detail route</div>}
            />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('ScanPage', () => {
  beforeEach(() => {
    vi.spyOn(clientModule.apiClient, 'findScans').mockResolvedValue({
      scans: scanFixtures,
      next_continuation: null,
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
    cleanup();
  });

  it('renders the compact intake surface without preview or confirmation controls', async () => {
    renderScanPage();

    const jobs = screen.getByRole('region', { name: 'Scan jobs' });

    const gameInput = within(jobs).getByRole('textbox', { name: 'Game' });
    expect((gameInput as HTMLInputElement).value).toBe('Magic: The Gathering');
    expect(
      within(jobs).getByRole('textbox', { name: 'Condition' }),
    ).toBeDefined();
    const finishInput = within(jobs).getByRole('textbox', { name: 'Finish' });
    expect((finishInput as HTMLInputElement).value).toBe('Normal');
    expect(finishInput.hasAttribute('disabled')).toBe(false);
    expect(within(jobs).getByLabelText(/Scanner JPEGs/)).toBeDefined();
    expect(
      (
        within(jobs).getByRole('button', {
          name: 'Create scan',
        }) as HTMLButtonElement
      ).disabled,
    ).toBe(true);
    expect(await within(jobs).findByText('review')).toBeDefined();
    const scanRow = within(jobs)
      .getByText('100')
      .closest('tr') as HTMLTableRowElement;
    expect(within(scanRow).getByText('Magic: The Gathering')).toBeDefined();
    expect(within(jobs).getByText('100')).toBeDefined();
    expect(within(jobs).getByText('Foil')).toBeDefined();
    expect(
      screen.queryByRole('region', { name: 'Selected scan files' }),
    ).toBeNull();
    expect(screen.queryByRole('checkbox')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Identify scan' })).toBeNull();
  });

  it('uses registry labels, explicit defaults, and scan capabilities', async () => {
    const games: Game[] = [
      {
        id: 'mtg',
        display_name: 'Card Game A',
        language: 'en',
        scanning_enabled: false,
        csv_import_enabled: false,
        sifting_enabled: true,
        default_sift_price_threshold: '0.30',
        default_finish_id: 'normal',
        scan_confirmation_name_keywords: [],
        scan_confirmation_set_keywords: [],
        scan_review_image_regions: [],
        finishes: [
          { id: 'foil', display_name: 'Gloss A' },
          { id: 'normal', display_name: 'Base A' },
        ],
      },
      {
        id: 'other-game',
        display_name: 'Card Game B',
        language: 'en',
        scanning_enabled: true,
        csv_import_enabled: false,
        sifting_enabled: false,
        default_sift_price_threshold: null,
        default_finish_id: 'etched',
        scan_confirmation_name_keywords: [],
        scan_confirmation_set_keywords: [],
        scan_review_image_regions: [],
        finishes: [
          { id: 'foil', display_name: 'Gloss B' },
          { id: 'etched', display_name: 'Etched B' },
        ],
      },
    ];
    const user = userEvent.setup();
    renderScanPage(games);

    const jobs = screen.getByRole('region', { name: 'Scan jobs' });
    const gameInput = within(jobs).getByRole('textbox', { name: 'Game' });
    const finishInput = within(jobs).getByRole('textbox', { name: 'Finish' });
    await within(jobs).findByText('review');
    expect(gameInput).toHaveProperty('value', 'Card Game B');
    expect(finishInput).toHaveProperty('value', 'Etched B');
    expect(within(jobs).getAllByText('Card Game A').length).toBeGreaterThan(0);
    expect(within(jobs).getAllByText('Base A').length).toBeGreaterThan(0);

    await user.click(gameInput);
    fireEvent.click(
      screen.getByRole('option', { name: 'Card Game A', hidden: true }),
    );
    expect(finishInput).toHaveProperty('value', 'Base A');
    expect(
      (
        within(jobs).getByRole('button', {
          name: 'Create scan',
        }) as HTMLButtonElement
      ).disabled,
    ).toBe(true);
    expect(
      within(jobs).getByText('Scanning is unavailable for Card Game A.'),
    ).toBeDefined();

    await user.click(gameInput);
    fireEvent.click(
      screen.getByRole('option', { name: 'Card Game B', hidden: true }),
    );
    expect(finishInput).toHaveProperty('value', 'Etched B');
  });

  it('offers Pokémon scanning with each registered finish', async () => {
    const pokemon: Game = {
      id: 'pokemon',
      display_name: 'Pokémon (EN)',
      language: 'en',
      scanning_enabled: true,
      csv_import_enabled: false,
      sifting_enabled: false,
      default_sift_price_threshold: null,
      default_finish_id: 'normal',
      finishes: [
        { id: 'normal', display_name: 'Normal' },
        { id: 'holofoil', display_name: 'Holofoil' },
        { id: 'reverse_holofoil', display_name: 'Reverse Holofoil' },
      ],
      scan_confirmation_name_keywords: [],
      scan_confirmation_set_keywords: [],
      scan_review_image_regions: [
        {
          id: 'set_and_number',
          display_name: 'Set and number',
          x: 0,
          y: 0.88,
          width: 0.5,
          height: 0.12,
        },
        {
          id: 'artwork_stamps_left',
          display_name: 'Left artwork stamps',
          x: 0,
          y: 0.32,
          width: 0.45,
          height: 0.22,
        },
        {
          id: 'artwork_stamps_right',
          display_name: 'Right artwork stamps',
          x: 0.55,
          y: 0.32,
          width: 0.45,
          height: 0.22,
        },
      ],
    };
    const user = userEvent.setup();
    renderScanPage([...REGISTERED_GAMES, pokemon]);

    const jobs = screen.getByRole('region', { name: 'Scan jobs' });
    const gameInput = within(jobs).getByRole('textbox', { name: 'Game' });
    const finishInput = within(jobs).getByRole('textbox', { name: 'Finish' });
    await user.click(gameInput);
    fireEvent.click(
      screen.getByRole('option', { name: 'Pokémon (EN)', hidden: true }),
    );
    expect(finishInput).toHaveProperty('value', 'Normal');
    expect(
      within(jobs).queryByText('Scanning is unavailable for Pokémon (EN).'),
    ).toBeNull();

    await user.click(finishInput);
    fireEvent.click(
      screen.getByRole('option', { name: 'Holofoil', hidden: true }),
    );
    expect(finishInput).toHaveProperty('value', 'Holofoil');

    await user.click(finishInput);
    fireEvent.click(
      screen.getByRole('option', {
        name: 'Reverse Holofoil',
        hidden: true,
      }),
    );
    expect(finishInput).toHaveProperty('value', 'Reverse Holofoil');
  });

  it.each([
    ['mtg', 'normal'],
    ['pokemon_cn', 'normal'],
    ['pokemon_cn', 'holofoil'],
  ] as const)(
    'uploads, identifies, and opens a %s %s scan',
    async (game, finish) => {
      const created = createScanResponse();
      const verified = scanDetail({
        game,
        finish,
        rows: [scanRow({ uploaded: true })],
      });
      const refreshedScan: ScanSummary = {
        ...scanFixtures[0],
        scan_id: 'scan-created',
        status: 'uploading',
        row_count: 1,
      };
      const findScans = vi
        .spyOn(clientModule.apiClient, 'findScans')
        .mockResolvedValueOnce({ scans: scanFixtures, next_continuation: null })
        .mockResolvedValueOnce({
          scans: [refreshedScan],
          next_continuation: null,
        });
      const createScan = vi
        .spyOn(clientModule.apiClient, 'createScan')
        .mockResolvedValue(created);
      const uploadBatch = vi
        .spyOn(uploaderModule.scanUploader, 'uploadBatch')
        .mockResolvedValue(undefined);
      const getScan = vi
        .spyOn(clientModule.apiClient, 'getScan')
        .mockResolvedValue(verified);
      const identifyScan = vi
        .spyOn(clientModule.apiClient, 'identifyScan')
        .mockResolvedValue(undefined);
      const user = userEvent.setup();
      const games = [
        ...REGISTERED_GAMES,
        {
          ...REGISTERED_GAMES[0],
          id: 'pokemon_cn',
          display_name: 'Pokémon (CN)',
          finishes: [
            { id: 'normal', display_name: 'Normal' },
            { id: 'holofoil', display_name: 'Holofoil' },
          ],
        },
      ];
      const { container } = renderScanPage(games);
      const jobs = screen.getByRole('region', { name: 'Scan jobs' });
      if (game === 'pokemon_cn') {
        await user.click(within(jobs).getByRole('textbox', { name: 'Game' }));
        fireEvent.click(
          screen.getByRole('option', { name: 'Pokémon (CN)', hidden: true }),
        );
      }
      if (finish === 'holofoil') {
        await user.click(within(jobs).getByRole('textbox', { name: 'Finish' }));
        fireEvent.click(
          screen.getByRole('option', { name: 'Holofoil', hidden: true }),
        );
      }
      const fileInput = container.querySelector('input[type="file"]');

      await user.upload(
        fileInput as HTMLInputElement,
        new File(['jpeg'], '001.jpg', { type: 'image/jpeg' }),
      );
      await user.click(screen.getByRole('button', { name: 'Create scan' }));

      expect(createScan).toHaveBeenCalledWith({
        game,
        condition: 'NM',
        finish,
        files: [{ filename: '001.jpg', size_bytes: 4 }],
      });
      expect(findScans).toHaveBeenCalledTimes(2);
      expect(uploadBatch).toHaveBeenCalledWith('scan-created', [
        { slot: created.rows[0], file: expect.any(File) },
      ]);
      expect(getScan).toHaveBeenCalledWith('scan-created');
      expect(identifyScan).toHaveBeenCalledWith('scan-created');
      expect(findScans.mock.invocationCallOrder[1]).toBeLessThan(
        uploadBatch.mock.invocationCallOrder[0],
      );
      expect(uploadBatch.mock.invocationCallOrder[0]).toBeLessThan(
        getScan.mock.invocationCallOrder[0],
      );
      expect(getScan.mock.invocationCallOrder[0]).toBeLessThan(
        identifyScan.mock.invocationCallOrder[0],
      );
      expect(await screen.findByText('Scan detail route')).toBeDefined();
    },
  );

  it('shows validation errors before creating a scan', async () => {
    const createScan = vi.spyOn(clientModule.apiClient, 'createScan');
    const user = userEvent.setup();
    const { container } = renderScanPage();
    const fileInput = container.querySelector('input[type="file"]');

    await user.upload(fileInput as HTMLInputElement, [
      new File([''], 'same.jpg', { type: 'image/jpeg' }),
      new File(['jpeg'], 'same.jpg', { type: 'image/jpeg' }),
      new File(['png'], 'other.jpg', { type: 'image/png' }),
    ]);

    const validationAlert = screen.getByRole('alert');
    expect(validationAlert.textContent).toContain('File names must be unique.');
    expect(validationAlert.textContent).toContain('Files must not be empty.');
    expect(validationAlert.textContent).toContain(
      'Only .jpg and .jpeg files are supported.',
    );
    expect(
      (screen.getByRole('button', { name: 'Create scan' }) as HTMLButtonElement)
        .disabled,
    ).toBe(true);
    expect(createScan).not.toHaveBeenCalled();
  });

  it('retains the files and leaves a failed job without retry controls', async () => {
    const created = createScanResponse();
    const failedSummary: ScanSummary = {
      ...scanFixtures[0],
      scan_id: 'scan-created',
      status: 'uploading',
      row_count: 1,
    };
    vi.spyOn(clientModule.apiClient, 'createScan').mockResolvedValue(created);
    vi.spyOn(clientModule.apiClient, 'findScans')
      .mockResolvedValueOnce({ scans: scanFixtures, next_continuation: null })
      .mockResolvedValueOnce({
        scans: [failedSummary],
        next_continuation: null,
      });
    vi.spyOn(uploaderModule.scanUploader, 'uploadBatch').mockRejectedValue(
      new Error('network interrupted'),
    );
    const user = userEvent.setup();
    const { container } = renderScanPage();
    const fileInput = container.querySelector(
      'input[type="file"]',
    ) as HTMLInputElement;
    await user.upload(
      fileInput,
      new File(['jpeg'], '001.jpg', { type: 'image/jpeg' }),
    );
    await user.click(screen.getByRole('button', { name: 'Create scan' }));

    expect(await screen.findAllByText('network interrupted')).not.toHaveLength(
      0,
    );
    expect(
      within(screen.getByRole('region', { name: 'Scan jobs' })).getByText(
        'uploading',
      ),
    ).toBeDefined();
    expect(fileInput.files).toHaveLength(1);
    expect(screen.queryByRole('button', { name: /retry|resume/i })).toBeNull();
  });

  it('opens a scan detail route when a table row is selected', async () => {
    const user = userEvent.setup();
    renderScanPage();

    await user.click(await screen.findByText('review'));

    expect(await screen.findByText('Scan detail route')).toBeDefined();
  });
});
