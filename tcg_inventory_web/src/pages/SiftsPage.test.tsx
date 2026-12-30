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
import { Notifications, notifications } from '@mantine/notifications';
import { Link, MemoryRouter, Route, Routes, useParams } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { apiClient } from '../api/client';
import type { CreateSiftResponse, Game } from '../api/client';
import { createFakeClient } from '../api/fake-client';
import { GamesProvider } from '../GamesProvider';
import { SiftsPage } from './SiftsPage';

const CSV = 'Name,Purchase price\nGlimpse,0.25';
let games: Game[];

function SiftDetailStub() {
  const { siftId } = useParams<{ siftId: string }>();
  return (
    <>
      <h1>Sift detail {siftId}</h1>
      <Link to="/sifts">Back to sifts</Link>
    </>
  );
}

function renderPage(registeredGames = games) {
  return render(
    <MantineProvider>
      <Notifications />
      <GamesProvider initialGames={registeredGames}>
        <MemoryRouter initialEntries={['/sifts']}>
          <Routes>
            <Route path="/sifts" element={<SiftsPage />} />
            <Route path="/sifts/:siftId" element={<SiftDetailStub />} />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

function fileInput() {
  return document.querySelector('input[type="file"]') as HTMLInputElement;
}

describe('SiftsPage', () => {
  beforeEach(async () => {
    notifications.clean();
    const fake = createFakeClient();
    games = (await fake.getGames()).games;
    games.push({
      ...games[0],
      id: 'second-game',
      display_name: 'Second game',
      sifting_enabled: false,
      default_sift_price_threshold: null,
    });
    vi.spyOn(apiClient, 'findSifts').mockImplementation(fake.findSifts);
    vi.spyOn(apiClient, 'createSift').mockImplementation(fake.createSift);
  });

  afterEach(() => {
    cleanup();
    notifications.clean();
    vi.restoreAllMocks();
  });

  it('shows history metadata and disables creation for unsupported games', async () => {
    const user = userEvent.setup();
    renderPage([...games].reverse());

    const row = (
      await screen.findByRole('link', { name: 'manabox-mixed-prices.csv' })
    ).closest('tr')!;
    expect(within(row).getByText('Starfall')).toBeDefined();
    expect(within(row).getByText('30')).toBeDefined();
    expect(within(row).getByText('USD 0.25')).toBeDefined();
    expect(row.querySelector('[data-field="created"]')?.textContent).toMatch(
      /\d/,
    );
    expect(screen.getByRole('textbox', { name: 'Game' })).toHaveProperty(
      'value',
      'Starfall',
    );
    expect(screen.getByLabelText('Minimum price (USD)')).toHaveProperty(
      'value',
      '0.30',
    );
    await user.click(screen.getByRole('textbox', { name: 'Game' }));
    expect(screen.getAllByRole('option', { hidden: true })).toHaveLength(
      games.length,
    );
    await user.click(
      screen.getByRole('option', { name: 'Second game', hidden: true }),
    );
    expect(screen.getByRole('button', { name: 'CSV export' })).toHaveProperty(
      'disabled',
      true,
    );
    expect(screen.getByText('Unavailable for this game')).toBeDefined();
    expect(screen.getByLabelText('Minimum price (USD)')).toHaveProperty(
      'disabled',
      true,
    );
    expect(screen.getByLabelText('Minimum price (USD)')).toHaveProperty(
      'value',
      '',
    );
    expect(screen.getByRole('button', { name: 'Create sift' })).toHaveProperty(
      'disabled',
      true,
    );
    expect(apiClient.createSift).not.toHaveBeenCalled();

    await user.click(screen.getByRole('textbox', { name: 'Game' }));
    await user.click(
      screen.getByRole('option', {
        name: 'Starfall',
        hidden: true,
      }),
    );
    expect(screen.getByRole('button', { name: 'CSV export' })).toHaveProperty(
      'disabled',
      false,
    );
    expect(screen.getByLabelText('Minimum price (USD)')).toHaveProperty(
      'disabled',
      false,
    );
    expect(screen.getByLabelText('Minimum price (USD)')).toHaveProperty(
      'value',
      '0.30',
    );
  });

  it('uses the registered default when selecting each game', async () => {
    // arrange
    const user = userEvent.setup();
    renderPage([
      { ...games[0], default_sift_price_threshold: '0.45' },
      {
        ...games[1],
        sifting_enabled: true,
        default_sift_price_threshold: '0.80',
      },
    ]);
    const threshold = screen.getByLabelText('Minimum price (USD)');
    expect(threshold).toHaveProperty('value', '0.45');

    // act
    fireEvent.change(threshold, { target: { value: '0.60' } });
    await user.click(screen.getByRole('textbox', { name: 'Game' }));
    await user.click(
      screen.getByRole('option', { name: 'Second game', hidden: true }),
    );

    // assert
    expect(threshold).toHaveProperty('value', '0.80');

    // act
    await user.click(screen.getByRole('textbox', { name: 'Game' }));
    await user.click(
      screen.getByRole('option', { name: 'Starfall', hidden: true }),
    );

    // assert
    expect(threshold).toHaveProperty('value', '0.45');
  });

  it('keeps history available when no games support creation', async () => {
    renderPage(games.map((game) => ({ ...game, sifting_enabled: false })));

    expect(
      await screen.findByRole('link', { name: 'manabox-mixed-prices.csv' }),
    ).toBeDefined();
    expect(
      screen.getByText('CSV sifting is unavailable for all registered games.'),
    ).toBeDefined();
    expect(screen.getByRole('textbox', { name: 'Game' })).toHaveProperty(
      'disabled',
      false,
    );
    expect(screen.getByRole('button', { name: 'CSV export' })).toHaveProperty(
      'disabled',
      true,
    );
    expect(screen.getByRole('button', { name: 'Create sift' })).toHaveProperty(
      'disabled',
      true,
    );
  });

  it.each([
    ['0.25', '0.25'],
    ['0.3', '0.30'],
    ['1.50', '1.50'],
    ['0', '0.00'],
  ])(
    'creates a sift at threshold %s and opens its detail page',
    async (threshold, formattedThreshold) => {
      // arrange
      const user = userEvent.setup();
      renderPage();
      await screen.findByRole('link', { name: 'manabox-mixed-prices.csv' });
      await user.upload(
        fileInput(),
        new File([CSV], 'bulk.csv', { type: 'text/csv' }),
      );
      fireEvent.change(screen.getByLabelText('Minimum price (USD)'), {
        target: { value: threshold },
      });

      // act
      await user.click(screen.getByRole('button', { name: 'Create sift' }));

      // assert
      expect(
        await screen.findByRole('heading', { name: 'Sift detail fake-sift-3' }),
      ).toBeDefined();
      expect(apiClient.createSift).toHaveBeenCalledWith(
        expect.any(String),
        'starfall',
        'bulk.csv',
        CSV,
        threshold,
      );
      await user.click(screen.getByRole('link', { name: 'Back to sifts' }));
      expect(
        await screen.findByRole('link', { name: 'bulk.csv' }),
      ).toBeDefined();
      const row = screen.getByRole('link', { name: 'bulk.csv' }).closest('tr')!;
      expect(within(row).getByText(`USD ${formattedThreshold}`)).toBeDefined();
    },
  );

  it('disables submission without a file or threshold and locks the form during creation', async () => {
    // arrange
    const user = userEvent.setup();
    let finish!: (value: CreateSiftResponse) => void;
    vi.mocked(apiClient.createSift).mockReturnValueOnce(
      new Promise((resolve) => {
        finish = resolve;
      }),
    );
    renderPage();
    expect(screen.getByRole('button', { name: 'Create sift' })).toHaveProperty(
      'disabled',
      true,
    );
    await user.upload(
      fileInput(),
      new File([CSV], 'bulk.csv', { type: 'text/csv' }),
    );
    fireEvent.change(screen.getByLabelText('Minimum price (USD)'), {
      target: { value: ' ' },
    });
    expect(screen.getByRole('button', { name: 'Create sift' })).toHaveProperty(
      'disabled',
      true,
    );
    fireEvent.change(screen.getByLabelText('Minimum price (USD)'), {
      target: { value: '0.25' },
    });

    // act
    await user.click(screen.getByRole('button', { name: 'Create sift' }));
    await waitFor(() => expect(apiClient.createSift).toHaveBeenCalledTimes(1));

    // assert
    expect(screen.getByRole('textbox', { name: 'Game' })).toHaveProperty(
      'disabled',
      true,
    );
    expect(screen.getByRole('button', { name: 'CSV export' })).toHaveProperty(
      'disabled',
      true,
    );
    expect(screen.getByLabelText('Minimum price (USD)')).toHaveProperty(
      'disabled',
      true,
    );
    expect(screen.getByRole('button', { name: 'Create sift' })).toHaveProperty(
      'disabled',
      true,
    );
    await act(async () => finish({ sift_id: 'created-sift' }));
    expect(
      screen.getByRole('heading', { name: 'Sift detail created-sift' }),
    ).toBeDefined();
  });

  it.each(['file', 'threshold', 'game'])(
    'retains the operation on retry and replaces it after changing the %s',
    async (field) => {
      const user = userEvent.setup();
      const create = vi
        .mocked(apiClient.createSift)
        .mockRejectedValue(new Error('Network unavailable'));
      renderPage(
        games.map((game) => ({
          ...game,
          sifting_enabled: true,
          default_sift_price_threshold: '0.30',
        })),
      );
      await user.upload(
        fileInput(),
        new File([CSV], 'bulk.csv', { type: 'text/csv' }),
      );
      await user.click(screen.getByRole('button', { name: 'Create sift' }));
      await waitFor(() => expect(create).toHaveBeenCalledTimes(1));
      await waitFor(() =>
        expect(
          screen.getByRole('button', { name: 'Create sift' }),
        ).toHaveProperty('disabled', false),
      );
      expect(screen.getAllByText('Network unavailable').length).toBeGreaterThan(
        0,
      );
      expect(screen.getByText('bulk.csv')).toBeDefined();
      await user.click(screen.getByRole('button', { name: 'Create sift' }));
      await waitFor(() => expect(create).toHaveBeenCalledTimes(2));
      expect(create.mock.calls[1][0]).toBe(create.mock.calls[0][0]);
      await waitFor(() =>
        expect(
          screen.getByRole('button', { name: 'Create sift' }),
        ).toHaveProperty('disabled', false),
      );

      if (field === 'file') {
        await user.upload(
          fileInput(),
          new File([CSV], 'other.csv', { type: 'text/csv' }),
        );
      } else if (field === 'threshold') {
        fireEvent.change(screen.getByLabelText('Minimum price (USD)'), {
          target: { value: '0.50' },
        });
      } else {
        await user.click(screen.getByRole('textbox', { name: 'Game' }));
        await user.click(
          screen.getByRole('option', { name: 'Second game', hidden: true }),
        );
        expect(
          screen.getByRole('button', { name: 'Create sift' }),
        ).toHaveProperty('disabled', true);
        await user.upload(
          fileInput(),
          new File([CSV], 'bulk.csv', { type: 'text/csv' }),
        );
      }
      await user.click(screen.getByRole('button', { name: 'Create sift' }));
      await waitFor(() => expect(create).toHaveBeenCalledTimes(3));
      expect(create.mock.calls[2][0]).not.toBe(create.mock.calls[0][0]);
    },
  );

  it('shows API validation errors without parsing or changing the CSV in the browser', async () => {
    const user = userEvent.setup();
    vi.mocked(apiClient.createSift).mockRejectedValue(
      new Error('row 2: Purchase price currency must be USD'),
    );
    renderPage();
    await user.upload(
      fileInput(),
      new File([CSV], 'invalid.csv', { type: 'text/csv' }),
    );
    await user.click(screen.getByRole('button', { name: 'Create sift' }));
    expect(
      await screen.findByText('row 2: Purchase price currency must be USD'),
    ).toBeDefined();
    expect(apiClient.createSift).toHaveBeenCalledWith(
      expect.any(String),
      'starfall',
      'invalid.csv',
      CSV,
      '0.30',
    );
  });

  it('retains history and continuation after a load-more error, then appends on retry', async () => {
    const user = userEvent.setup();
    const fake = createFakeClient();
    const { sifts } = await fake.findSifts();
    vi.mocked(apiClient.findSifts)
      .mockResolvedValueOnce({ sifts: [sifts[0]], next_continuation: 'page-2' })
      .mockRejectedValueOnce(new Error('History unavailable'))
      .mockResolvedValueOnce({ sifts: [sifts[1]], next_continuation: null });
    renderPage();
    await screen.findByRole('link', { name: sifts[0].filename! });
    await user.click(screen.getByRole('button', { name: 'Load more' }));
    expect(await screen.findByText('History unavailable')).toBeDefined();
    expect(
      screen.getByRole('link', { name: sifts[0].filename! }),
    ).toBeDefined();
    await user.click(screen.getByRole('button', { name: 'Load more' }));
    expect(
      await screen.findByRole('link', { name: sifts[1].filename! }),
    ).toBeDefined();
    expect(vi.mocked(apiClient.findSifts).mock.calls.slice(1)).toEqual([
      [{ continuation: 'page-2' }],
      [{ continuation: 'page-2' }],
    ]);
    expect(screen.queryByRole('button', { name: 'Load more' })).toBeNull();
  });

  it.each(['row', 'cell', 'link', 'keyboard'])(
    'opens history by activating the %s',
    async (target) => {
      // arrange
      const user = userEvent.setup();
      renderPage();
      const link = await screen.findByRole('link', {
        name: 'manabox-mixed-prices.csv',
      });
      const row = link.closest('tr')!;

      // act
      if (target === 'keyboard') {
        link.focus();
        await user.keyboard('{Enter}');
      } else {
        await user.click(
          target === 'row'
            ? row
            : target === 'cell'
              ? within(row).getByText('Starfall')
              : link,
        );
      }

      // assert
      expect(
        await screen.findByRole('heading', {
          name: 'Sift detail fake-sift-2',
        }),
      ).toBeDefined();
    },
  );

  it('shows an empty state and uses the sift ID for absent filenames', async () => {
    vi.mocked(apiClient.findSifts).mockResolvedValueOnce({
      sifts: [],
      next_continuation: null,
    });
    const page = renderPage();
    expect(await screen.findByText('No sifts yet.')).toBeDefined();
    page.unmount();
    const fake = createFakeClient();
    const { sifts } = await fake.findSifts();
    vi.mocked(apiClient.findSifts).mockResolvedValueOnce({
      sifts: [{ ...sifts[0], filename: null }],
      next_continuation: null,
    });
    renderPage();
    expect(
      await screen.findByRole('link', { name: sifts[0].sift_id }),
    ).toHaveProperty('pathname', `/sifts/${sifts[0].sift_id}`);
  });

  it('shows history loading and errors independently from creation', async () => {
    vi.mocked(apiClient.findSifts).mockRejectedValueOnce(
      new Error('History service unavailable'),
    );
    renderPage();
    expect(screen.getByLabelText('Loading collection')).toBeDefined();
    expect(await screen.findByText('Sifts could not be loaded')).toBeDefined();
    expect(screen.getByText('History service unavailable')).toBeDefined();
    expect(screen.getByRole('button', { name: 'CSV export' })).toHaveProperty(
      'disabled',
      false,
    );
  });
});
