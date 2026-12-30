import { act, cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { apiClient } from '../api/client';
import type { Game, SiftDetail } from '../api/client';
import { createFakeClient } from '../api/fake-client';
import { GamesProvider } from '../GamesProvider';
import { SiftDetailPage } from './SiftDetailPage';

let games: Game[];

function renderDetail() {
  return render(
    <MantineProvider>
      <GamesProvider initialGames={games}>
        <MemoryRouter initialEntries={['/sifts/fake-sift-1']}>
          <Link to="/sifts/fake-sift-2">Open second sift</Link>
          <Routes>
            <Route path="/sifts/:siftId" element={<SiftDetailPage />} />
            <Route path="/sifts" element={<h1>Sift history</h1>} />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('SiftDetailPage', () => {
  beforeEach(async () => {
    const fake = createFakeClient();
    games = (await fake.getGames()).games;
    vi.spyOn(apiClient, 'getSift').mockImplementation(fake.getSift);
  });

  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it.each([
    ['0.25', '0.25'],
    ['0.3', '0.30'],
    ['1.50', '1.50'],
    ['0', '0.00'],
  ])(
    'loads a directly opened sift and displays metadata with an inclusive threshold of %s',
    async (threshold, formattedThreshold) => {
      // arrange
      const detail = await createFakeClient().getSift('fake-sift-1');
      vi.mocked(apiClient.getSift).mockResolvedValueOnce({
        ...detail,
        price_threshold: threshold,
      });

      // act
      renderDetail();

      // assert
      expect(screen.getByLabelText('Loading collection')).toBeDefined();
      expect(
        await screen.findByRole('heading', { name: 'manabox-all-below.csv' }),
      ).toBeDefined();
      expect(screen.getByText(/Starfall · Created/)).toBeDefined();
      expect(screen.getByText('3')).toBeDefined();
      expect(
        screen.getByText(`USD ${formattedThreshold} or above`),
      ).toBeDefined();
      expect(apiClient.getSift).toHaveBeenCalledWith('fake-sift-1');
    },
  );

  it('uses the sift ID when no filename is available and provides back navigation', async () => {
    const user = userEvent.setup();
    const detail = await createFakeClient().getSift('fake-sift-1');
    vi.mocked(apiClient.getSift).mockResolvedValueOnce({
      ...detail,
      filename: null,
    });
    renderDetail();

    expect(
      await screen.findByRole('heading', { name: 'fake-sift-1' }),
    ).toBeDefined();
    await user.click(screen.getByRole('link', { name: 'Back to sifts' }));
    expect(
      await screen.findByRole('heading', { name: 'Sift history' }),
    ).toBeDefined();
  });

  it('keeps back navigation available while loading', async () => {
    const user = userEvent.setup();
    let finish!: (value: SiftDetail) => void;
    vi.mocked(apiClient.getSift).mockReturnValueOnce(
      new Promise((resolve) => {
        finish = resolve;
      }),
    );
    renderDetail();

    expect(screen.getByLabelText('Loading collection')).toBeDefined();
    await user.click(screen.getByRole('link', { name: 'Back to sifts' }));
    expect(
      await screen.findByRole('heading', { name: 'Sift history' }),
    ).toBeDefined();
    await act(async () => {
      finish(await createFakeClient().getSift('fake-sift-1'));
    });
    expect(screen.getByRole('heading', { name: 'Sift history' })).toBeDefined();
  });

  it('shows request errors and allows returning to history', async () => {
    const user = userEvent.setup();
    vi.mocked(apiClient.getSift).mockRejectedValueOnce(new Error('Not Found'));
    renderDetail();

    expect(await screen.findByText('Sift could not be loaded')).toBeDefined();
    expect(screen.getByText('Not Found')).toBeDefined();
    await user.click(screen.getByRole('link', { name: 'Back to sifts' }));
    expect(
      await screen.findByRole('heading', { name: 'Sift history' }),
    ).toBeDefined();
  });

  it('discards an earlier response after the route changes', async () => {
    const user = userEvent.setup();
    let finishFirst!: (value: SiftDetail) => void;
    vi.mocked(apiClient.getSift).mockReturnValueOnce(
      new Promise((resolve) => {
        finishFirst = resolve;
      }),
    );
    renderDetail();
    await user.click(screen.getByRole('link', { name: 'Open second sift' }));
    expect(
      await screen.findByRole('heading', { name: 'manabox-mixed-prices.csv' }),
    ).toBeDefined();

    await act(async () => {
      finishFirst(await createFakeClient().getSift('fake-sift-1'));
    });

    expect(
      screen.queryByRole('heading', { name: 'manabox-all-below.csv' }),
    ).toBeNull();
    expect(
      screen.getByRole('heading', { name: 'manabox-mixed-prices.csv' }),
    ).toBeDefined();
    expect(apiClient.getSift).toHaveBeenCalledTimes(2);
  });

  it('clears the previous detail while loading a different route', async () => {
    const user = userEvent.setup();
    const fake = createFakeClient();
    let finishSecond!: (value: SiftDetail) => void;
    vi.mocked(apiClient.getSift)
      .mockResolvedValueOnce(await fake.getSift('fake-sift-1'))
      .mockReturnValueOnce(
        new Promise((resolve) => {
          finishSecond = resolve;
        }),
      );
    renderDetail();
    await screen.findByRole('heading', { name: 'manabox-all-below.csv' });
    await user.click(screen.getByRole('link', { name: 'Open second sift' }));

    await waitFor(() =>
      expect(screen.getByLabelText('Loading collection')).toBeDefined(),
    );
    expect(
      screen.queryByRole('heading', { name: 'manabox-all-below.csv' }),
    ).toBeNull();
    await act(async () => {
      finishSecond(await fake.getSift('fake-sift-2'));
    });
    expect(
      await screen.findByRole('heading', { name: 'manabox-mixed-prices.csv' }),
    ).toBeDefined();
  });

  it('resets show all on a different sift without refetching when toggling', async () => {
    // arrange
    const user = userEvent.setup();
    renderDetail();
    await screen.findByRole('heading', { name: 'manabox-all-below.csv' });

    // act
    await user.click(screen.getByRole('switch', { name: 'Show all' }));
    expect(
      screen.getByRole('listitem', { name: 'Card 1: Cloud Isle' }),
    ).toBeDefined();
    expect(apiClient.getSift).toHaveBeenCalledTimes(1);
    await user.click(screen.getByRole('link', { name: 'Open second sift' }));
    await screen.findByRole('heading', { name: 'manabox-mixed-prices.csv' });

    // assert
    expect(
      (screen.getByRole('switch', { name: 'Show all' }) as HTMLInputElement)
        .checked,
    ).toBe(false);
    expect(
      screen.queryByRole('listitem', { name: 'Card 1: Reflect' }),
    ).toBeNull();
    expect(screen.getByText('3 to pull')).toBeDefined();
    expect(apiClient.getSift).toHaveBeenCalledTimes(2);
  });
});
