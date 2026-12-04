import {
  render,
  screen,
  waitFor,
  cleanup,
  fireEvent,
  within,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { Notifications } from '@mantine/notifications';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { SkuDetailPage } from './SkuDetailPage';
import { GamesProvider } from '../GamesProvider';
import * as clientModule from '../api/client';
import type { Game, Sku, SkuUnit } from '../api/client';

const REGISTERED_GAMES: Game[] = [
  {
    id: 'mtg',
    display_name: 'Magic: The Gathering',
    language: 'en',
    scanning_enabled: true,
    csv_import_enabled: true,
    sifting_enabled: true,
    default_finish_id: 'normal',
    scan_review_image_regions: [],
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'foil', display_name: 'Foil' },
      { id: 'etched', display_name: 'Etched' },
    ],
  },
];

const SCRYFALL_ID = 'aaaa1111-2222-4333-8444-555566667777';

const nmUnits: SkuUnit[] = [
  {
    sequence_number: 3,
    location: 'A0-3',
    status: 'reserved',
    photos: ['photo-reserved'],
    created_at: 1700000000,
    updated_at: null,
  },
  {
    sequence_number: 40,
    location: 'A0-40',
    status: 'in_stock',
    photos: ['photo-front', 'photo-back'],
    created_at: 1700000000,
    updated_at: null,
  },
  {
    sequence_number: 152,
    location: 'A1-52',
    status: 'in_stock',
    photos: [],
    created_at: 1700000000,
    updated_at: null,
  },
  {
    sequence_number: 480,
    location: 'A4-80',
    status: 'sold',
    photos: [],
    created_at: 1700000000,
    updated_at: null,
  },
];

const lpUnits: SkuUnit[] = [
  {
    sequence_number: 40,
    location: 'A0-40',
    status: 'in_stock',
    photos: [],
    created_at: 1700000000,
    updated_at: null,
  },
];

const nmDetail: Sku = {
  sku_id: `${SCRYFALL_ID}#normal#NM`,
  game: 'mtg',
  external_id: SCRYFALL_ID,
  name: 'Sol Ring',
  set_code: 'cmr',
  set_name: 'Commander Legends',
  collector_number: '472',
  finish: 'normal',
  condition: 'NM',
  price: 2.5,
};

const lpDetail: Sku = {
  sku_id: `${SCRYFALL_ID}#normal#LP`,
  game: 'mtg',
  external_id: SCRYFALL_ID,
  name: 'Sol Ring',
  set_code: 'cmr',
  set_name: 'Commander Legends',
  collector_number: '472',
  finish: 'normal',
  condition: 'LP',
  price: null,
};

function renderSkuDetailPage(skuId = nmDetail.sku_id) {
  return render(
    <MantineProvider env="test">
      <Notifications />
      <GamesProvider initialGames={REGISTERED_GAMES}>
        <MemoryRouter
          initialEntries={[`/inventory/${encodeURIComponent(skuId)}`]}
        >
          <Routes>
            <Route path="/inventory" element={<div>Inventory page</div>} />
            <Route path="/inventory/:skuId" element={<SkuDetailPage />} />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('SkuDetailPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(clientModule.apiClient, 'getSku').mockImplementation(
      async (skuId) => {
        if (skuId === nmDetail.sku_id) {
          return { sku: structuredClone(nmDetail) };
        }
        if (skuId === lpDetail.sku_id) {
          return { sku: structuredClone(lpDetail) };
        }
        throw new Error('Not Found');
      },
    );
    vi.spyOn(clientModule.apiClient, 'findUnits').mockImplementation(
      async ({ sku_id }) => ({
        units: structuredClone(
          sku_id === nmDetail.sku_id
            ? nmUnits
            : sku_id === lpDetail.sku_id
              ? lpUnits
              : [],
        ),
        next_continuation: null,
      }),
    );
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockResolvedValue({
      images: [
        {
          external_id: SCRYFALL_ID,
          image_urls: {
            small: null,
            normal: 'https://images.test/catalog-image',
          },
        },
      ],
    });
    vi.spyOn(clientModule.apiClient, 'findPhotos').mockImplementation(
      async ({ photo_ids }) => ({
        photos: photo_ids.map((photo_id) => ({
          photo_id,
          url: `https://example.com/${photo_id}.jpg`,
        })),
      }),
    );
  });

  afterEach(() => {
    cleanup();
  });

  it('renders the SKU header, catalog image, and units', async () => {
    renderSkuDetailPage();

    expect(
      await screen.findByRole('heading', { name: 'Sol Ring' }),
    ).toBeDefined();
    expect(screen.getByText(/Commander Legends \(CMR\)/)).toBeDefined();
    expect(screen.getByText('$2.50')).toBeDefined();
    expect(screen.queryByText(/In stock:|Reserved:|Sold:/)).toBeNull();
    expect(screen.getByRole('region', { name: 'Card overview' })).toBeDefined();
    expect(screen.getByRole('region', { name: 'Units' })).toBeDefined();
    expect(screen.getByRole('heading', { name: 'Units' })).toBeDefined();

    const image = await screen.findByRole('img', { name: 'Sol Ring' });
    expect(image.getAttribute('src')).toBe('https://images.test/catalog-image');

    for (const location of ['A0-3', 'A0-40', 'A1-52', 'A4-80']) {
      expect(screen.getByText(location)).toBeDefined();
    }
    expect(screen.getByText('reserved')).toBeDefined();
    expect(screen.getByText('sold')).toBeDefined();
    expect(screen.getAllByRole('button', { name: 'Remove' })).toHaveLength(2);
    expect(
      screen.getAllByRole('button', { name: 'Edit condition' }),
    ).toHaveLength(2);
    for (const action of ['Edit condition', 'Remove']) {
      const button = screen.getAllByRole('button', { name: action })[0];
      expect(button.textContent).toBe('');
      expect(button.querySelector('svg')).not.toBeNull();
    }
  });

  it('loads every unit page, including empty intermediate pages, before rendering', async () => {
    vi.spyOn(clientModule.apiClient, 'findUnits')
      .mockResolvedValueOnce({
        units: [nmUnits[0]],
        next_continuation: 'opaque-1',
      })
      .mockResolvedValueOnce({ units: [], next_continuation: 'opaque-2' })
      .mockResolvedValueOnce({
        units: nmUnits.slice(1),
        next_continuation: null,
      });

    renderSkuDetailPage();

    expect(await screen.findByText('A4-80')).toBeDefined();
    expect(clientModule.apiClient.findUnits).toHaveBeenNthCalledWith(1, {
      sku_id: nmDetail.sku_id,
      limit: 100,
      continuation: undefined,
    });
    expect(clientModule.apiClient.findUnits).toHaveBeenNthCalledWith(2, {
      sku_id: nmDetail.sku_id,
      limit: 100,
      continuation: 'opaque-1',
    });
    expect(clientModule.apiClient.findUnits).toHaveBeenNthCalledWith(3, {
      sku_id: nmDetail.sku_id,
      limit: 100,
      continuation: 'opaque-2',
    });
    expect(
      screen.getByAltText('Listing photo photo-front').getAttribute('src'),
    ).toBe('https://example.com/photo-front.jpg');
  });

  it('does not render partial units when a later page fails', async () => {
    vi.spyOn(clientModule.apiClient, 'findUnits')
      .mockResolvedValueOnce({
        units: [nmUnits[0]],
        next_continuation: 'opaque-next',
      })
      .mockRejectedValueOnce(new Error('later unit page failed'));

    renderSkuDetailPage();

    expect(await screen.findByText('Sol Ring')).toBeDefined();
    expect(await screen.findByText('later unit page failed')).toBeDefined();
    expect(screen.queryByText('A0-3')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Remove' })).toBeNull();
  });

  it('shows the image placeholder when Catalog has no card image', async () => {
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockResolvedValue({
      images: [
        { external_id: SCRYFALL_ID, image_urls: { small: null, normal: null } },
      ],
    });

    renderSkuDetailPage();

    const image = await screen.findByRole('img', { name: 'Sol Ring' });
    expect(image.getAttribute('src')).toMatch(/^data:image\/svg\+xml/);
  });

  it('shows the image placeholder when the card image fails to load', async () => {
    vi.spyOn(clientModule.apiClient, 'getSku').mockResolvedValue({
      sku: nmDetail,
    });

    renderSkuDetailPage();

    const image = await screen.findByRole('img', { name: 'Sol Ring' });
    fireEvent.error(image);

    await waitFor(() =>
      expect(image.getAttribute('src')).toMatch(/^data:image\/svg\+xml/),
    );
  });

  it('keeps inventory controls usable when Catalog image lookup fails', async () => {
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockRejectedValue(
      new Error('catalog is temporarily unavailable'),
    );

    renderSkuDetailPage();

    expect(
      await screen.findByText('catalog is temporarily unavailable'),
    ).toBeDefined();
    expect(screen.getAllByRole('button', { name: 'Remove' })).toHaveLength(2);
    expect(screen.getByRole('region', { name: 'Units' })).toBeDefined();
    expect(
      screen.getByRole('img', { name: 'Sol Ring' }).getAttribute('src'),
    ).toMatch(/^data:image\/svg\+xml/);
  });

  it('removes a unit with a reason and refreshes the unit list', async () => {
    vi.spyOn(clientModule.apiClient, 'deleteUnit').mockResolvedValue(undefined);
    vi.spyOn(clientModule.apiClient, 'findUnits')
      .mockResolvedValueOnce({
        units: structuredClone(nmUnits),
        next_continuation: null,
      })
      .mockResolvedValueOnce({
        units: nmUnits.filter((unit) => unit.sequence_number !== 40),
        next_continuation: null,
      });

    const user = userEvent.setup();
    renderSkuDetailPage();
    await screen.findByRole('heading', { name: 'Sol Ring' });

    await user.click(screen.getAllByRole('button', { name: 'Remove' })[0]);
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText(/This cannot be undone/)).toBeDefined();

    await user.type(
      within(dialog).getByLabelText('Reason (optional)'),
      'damaged',
    );
    await user.click(within(dialog).getByRole('button', { name: 'Remove' }));

    await waitFor(() => expect(screen.queryByText('A0-40')).toBeNull());
    expect(clientModule.apiClient.deleteUnit).toHaveBeenCalledWith(
      nmDetail.sku_id,
      40,
      'damaged',
    );
    expect(screen.getByText('3 units')).toBeDefined();
  });

  it('removes a unit without a reason', async () => {
    vi.spyOn(clientModule.apiClient, 'deleteUnit').mockResolvedValue(undefined);

    const user = userEvent.setup();
    renderSkuDetailPage();
    await screen.findByRole('heading', { name: 'Sol Ring' });

    await user.click(screen.getAllByRole('button', { name: 'Remove' })[0]);
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Remove' }));

    await waitFor(() => {
      expect(clientModule.apiClient.deleteUnit).toHaveBeenCalledWith(
        nmDetail.sku_id,
        40,
        undefined,
      );
    });
  });

  it('changes a unit condition and navigates to the new SKU', async () => {
    vi.spyOn(clientModule.apiClient, 'updateUnit').mockResolvedValue({
      sku_id: lpDetail.sku_id,
    });

    const user = userEvent.setup();
    renderSkuDetailPage();
    await screen.findByRole('heading', { name: 'Sol Ring' });

    await user.click(
      screen.getAllByRole('button', { name: 'Edit condition' })[0],
    );
    const dialog = await screen.findByRole('dialog');
    await user.click(
      within(dialog).getByRole('textbox', { name: 'New condition' }),
    );
    await user.click(await screen.findByRole('option', { name: 'LP' }));
    await user.click(within(dialog).getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(clientModule.apiClient.updateUnit).toHaveBeenCalledWith(
        nmDetail.sku_id,
        40,
        'LP',
      );
    });
    await waitFor(() => {
      expect(clientModule.apiClient.getSku).toHaveBeenLastCalledWith(
        lpDetail.sku_id,
      );
    });
    expect(await screen.findByText('LP')).toBeDefined();
  });

  it('renders view-only photo thumbnails on photographed units of any status', async () => {
    renderSkuDetailPage();
    await screen.findByRole('heading', { name: 'Sol Ring' });

    const inStockRow = screen.getByText('A0-40').closest('tr') as HTMLElement;
    const reservedRow = screen.getByText('A0-3').closest('tr') as HTMLElement;
    const photoLessRow = screen.getByText('A1-52').closest('tr') as HTMLElement;
    const soldRow = screen.getByText('A4-80').closest('tr') as HTMLElement;

    const front = within(inStockRow).getByAltText('Listing photo photo-front');
    const back = within(inStockRow).getByAltText('Listing photo photo-back');
    expect(front.getAttribute('src')).toBe(
      'https://example.com/photo-front.jpg',
    );
    expect(back.getAttribute('src')).toBe('https://example.com/photo-back.jpg');

    const reserved = within(reservedRow).getByAltText(
      'Listing photo photo-reserved',
    );
    expect(reserved.getAttribute('src')).toBe(
      'https://example.com/photo-reserved.jpg',
    );

    expect(within(photoLessRow).queryByAltText(/Listing photo/)).toBeNull();
    expect(within(soldRow).queryByAltText(/Listing photo/)).toBeNull();
  });

  it('does not render photo management controls on any unit', async () => {
    renderSkuDetailPage();
    await screen.findByRole('heading', { name: 'Sol Ring' });

    expect(screen.queryByText('Needs photos')).toBeNull();
    expect(screen.queryByLabelText(/add photo/i)).toBeNull();
    expect(screen.queryByRole('button', { name: /remove photo/i })).toBeNull();
    expect(document.querySelector('input[type="file"]')).toBeNull();
    expect(screen.getAllByRole('button', { name: 'Remove' })).toHaveLength(2);
    expect(
      screen.getAllByRole('button', { name: 'Edit condition' }),
    ).toHaveLength(2);
  });

  it('shows an error state for an unknown SKU', async () => {
    const user = userEvent.setup();
    renderSkuDetailPage('missing#normal#NM');

    expect(await screen.findByText('Not Found')).toBeDefined();

    await user.click(screen.getByRole('button', { name: 'Back to inventory' }));
    expect(await screen.findByText('Inventory page')).toBeDefined();
  });
});
