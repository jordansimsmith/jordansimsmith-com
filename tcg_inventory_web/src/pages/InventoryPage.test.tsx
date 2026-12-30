import {
  render,
  screen,
  waitFor,
  cleanup,
  within,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { Notifications } from '@mantine/notifications';
import {
  MemoryRouter,
  Routes,
  Route,
  useNavigate,
  useParams,
} from 'react-router-dom';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { InventoryPage } from './InventoryPage';
import { GamesProvider } from '../GamesProvider';
import * as clientModule from '../api/client';
import type { Game, Sku } from '../api/client';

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
  {
    id: 'pokemon',
    display_name: 'Pokémon (EN)',
    language: 'en',
    scanning_enabled: false,
    csv_import_enabled: false,
    sifting_enabled: false,
    default_sift_price_threshold: null,
    default_finish_id: 'normal',
    scan_confirmation_name_keywords: [],
    scan_confirmation_set_keywords: [],
    scan_review_image_regions: [],
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'holofoil', display_name: 'Holofoil' },
      { id: 'reverse_holofoil', display_name: 'Reverse Holofoil' },
    ],
  },
];

const skuFixtures: Sku[] = [
  {
    sku_id: '11111111-1111-4111-8111-111111111111#normal#NM',
    game: 'mtg',
    external_id: 'lightning-bolt',
    name: 'Lightning Bolt',
    set_code: 'sta',
    set_name: 'Strixhaven Mystical Archive',
    collector_number: '42',
    finish: 'normal',
    condition: 'NM',
    price: 1.5,
  },
  {
    sku_id: '22222222-2222-4222-8222-222222222222#foil#LP',
    game: 'mtg',
    external_id: 'opt',
    name: 'Opt',
    set_code: 'dom',
    set_name: 'Dominaria',
    collector_number: '60',
    finish: 'foil',
    condition: 'LP',
    price: 0,
  },
  {
    sku_id: '33333333-3333-4333-8333-333333333333#normal#MP',
    game: 'mtg',
    external_id: 'sol-ring',
    name: 'Sol Ring',
    set_code: 'cmr',
    set_name: 'Commander Legends',
    collector_number: '331',
    finish: 'normal',
    condition: 'MP',
    price: 0.3,
  },
  {
    sku_id: 'pokemon#tcgplayer#283917#reverse_holofoil#NM',
    game: 'pokemon',
    external_id: '283917',
    name: 'Abomasnow',
    set_code: 'lost-origin',
    set_name: 'Lost Origin',
    collector_number: '043/196',
    finish: 'reverse_holofoil',
    condition: 'NM',
    price: 7.5,
  },
];

function SkuDetailStub() {
  const { skuId } = useParams<{ skuId: string }>();
  const navigate = useNavigate();
  return (
    <div>
      SKU detail {skuId}
      <button onClick={() => navigate(-1)}>Back</button>
    </div>
  );
}

function renderInventoryPage(games?: Game[], initialEntry = '/inventory') {
  return render(
    <MantineProvider>
      <Notifications />
      <GamesProvider initialGames={games ?? REGISTERED_GAMES}>
        <MemoryRouter initialEntries={[initialEntry]}>
          <Routes>
            <Route path="/inventory" element={<InventoryPage />} />
            <Route path="/inventory/:skuId" element={<SkuDetailStub />} />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('InventoryPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(clientModule.apiClient, 'findSkus').mockImplementation(
      async (params) => {
        const search = params.search?.toLowerCase() ?? '';
        return {
          skus: skuFixtures.filter(
            (sku) =>
              sku.game === params.game &&
              sku.name.toLowerCase().startsWith(search),
          ),
          next_continuation: null,
        };
      },
    );
  });

  afterEach(() => {
    cleanup();
  });

  it('renders SKU rows with their fields', async () => {
    renderInventoryPage();

    const row = (await screen.findByText('Lightning Bolt')).closest(
      'tr',
    ) as HTMLTableRowElement;

    expect(within(row).getByText('STA')).toBeDefined();
    expect(within(row).getByText('STA').getAttribute('title')).toBe(
      'Strixhaven Mystical Archive',
    );
    expect(within(row).getByText('42')).toBeDefined();
    expect(within(row).getByText('Normal')).toBeDefined();
    expect(within(row).getByText('NM')).toBeDefined();
    expect(within(row).getByText('$1.50')).toBeDefined();
    expect(screen.getByText('Opt')).toBeDefined();
    expect(screen.getByText('$0.00')).toBeDefined();
    expect(screen.getByText('Sol Ring')).toBeDefined();
  });

  it('shows Pokémon inventory and its registered finish label', async () => {
    const user = userEvent.setup();
    renderInventoryPage();

    await user.click(await screen.findByRole('tab', { name: 'Pokémon (EN)' }));

    const row = (await screen.findByText('Abomasnow')).closest(
      'tr',
    ) as HTMLTableRowElement;
    expect(within(row).getByText('Reverse Holofoil')).toBeDefined();
    expect(within(row).getByText('043/196')).toBeDefined();
    expect(clientModule.apiClient.findSkus).toHaveBeenLastCalledWith({
      game: 'pokemon',
      search: undefined,
    });
  });

  it('uses game names from the registry', async () => {
    renderInventoryPage([
      {
        id: 'mtg',
        display_name: 'Registry Supplied Name',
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
          { id: 'normal', display_name: 'Base' },
          { id: 'foil', display_name: 'Shiny' },
        ],
      },
    ]);

    expect(
      await screen.findByRole('tab', { name: 'Registry Supplied Name' }),
    ).toBeDefined();
    expect(
      screen.getByRole('textbox', {
        name: 'Search Registry Supplied Name inventory',
      }),
    ).toBeDefined();
  });

  it('filters rows with prefix search', async () => {
    const user = userEvent.setup();
    renderInventoryPage();
    await screen.findByText('Lightning Bolt');

    await user.type(
      screen.getByLabelText('Search Magic: The Gathering inventory'),
      'sol',
    );

    await waitFor(() => {
      expect(screen.queryByText('Lightning Bolt')).toBeNull();
    });
    expect(screen.getByText('Sol Ring')).toBeDefined();
    expect(clientModule.apiClient.findSkus).toHaveBeenLastCalledWith({
      game: 'mtg',
      search: 'sol',
    });
  });

  it('focuses the active game search with slash', async () => {
    const user = userEvent.setup();
    renderInventoryPage();
    await screen.findByText('Lightning Bolt');

    await user.keyboard('/');

    const search = screen.getByRole('textbox', {
      name: 'Search Magic: The Gathering inventory',
    });
    expect(document.activeElement).toBe(search);
    expect(search).toHaveProperty('value', '');
  });

  it('does not steal slash while typing in a control', async () => {
    const user = userEvent.setup();
    renderInventoryPage();
    await screen.findByText('Lightning Bolt');

    const search = screen.getByRole('textbox', {
      name: 'Search Magic: The Gathering inventory',
    });
    await user.click(search);
    await user.keyboard('/');

    expect(search).toHaveProperty('value', '/');
  });

  it('navigates when a row is clicked', async () => {
    const user = userEvent.setup();
    renderInventoryPage();
    await screen.findByText('Sol Ring');

    await user.click(screen.getByText('Sol Ring'));

    await waitFor(() => {
      expect(
        screen.getByText(`SKU detail ${skuFixtures[2].sku_id}`),
      ).toBeDefined();
    });
  });

  it('restores the game and search from the URL after returning from a card', async () => {
    const user = userEvent.setup();
    renderInventoryPage();
    await user.click(await screen.findByRole('tab', { name: 'Pokémon (EN)' }));
    const search = screen.getByLabelText('Search Pokémon (EN) inventory');
    await user.type(search, 'Abo');
    await screen.findByText('Abomasnow');
    await user.click(screen.getByText('Abomasnow'));
    await user.click(screen.getByRole('button', { name: 'Back' }));

    expect(
      screen
        .getByRole('tab', { name: 'Pokémon (EN)' })
        .getAttribute('aria-selected'),
    ).toBe('true');
    expect(
      screen.getByLabelText('Search Pokémon (EN) inventory'),
    ).toHaveProperty('value', 'Abo');
    await screen.findByText('Abomasnow');
    expect(clientModule.apiClient.findSkus).toHaveBeenLastCalledWith({
      game: 'pokemon',
      search: 'Abo',
    });
  });

  it('loads a game and search from a URL', async () => {
    renderInventoryPage(undefined, '/inventory?game=mtg&search=sol');
    expect(await screen.findByText('Sol Ring')).toBeDefined();
    expect(screen.queryByText('Lightning Bolt')).toBeNull();
    expect(
      screen.getByLabelText('Search Magic: The Gathering inventory'),
    ).toHaveProperty('value', 'sol');
  });

  it('shows an empty state when no SKUs match', async () => {
    vi.spyOn(clientModule.apiClient, 'findSkus').mockResolvedValue({
      skus: [],
      next_continuation: null,
    });

    renderInventoryPage();

    expect(await screen.findByText('No SKUs found.')).toBeDefined();
  });
});
