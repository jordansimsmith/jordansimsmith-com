import {
  render,
  screen,
  act,
  cleanup,
  fireEvent,
  waitFor,
  within,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { Notifications } from '@mantine/notifications';
import { Link, MemoryRouter, Routes, Route } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { OrderDetailPage } from './OrderDetailPage';
import { GamesProvider } from '../GamesProvider';
import * as clientModule from '../api/client';
import type { FindCardImagesResponse, Game, OrderDetail } from '../api/client';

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
  {
    id: 'pokemon',
    display_name: 'Pokémon (EN)',
    language: 'en',
    scanning_enabled: false,
    csv_import_enabled: false,
    sifting_enabled: false,
    default_finish_id: 'normal',
    scan_review_image_regions: [],
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'holofoil', display_name: 'Holofoil' },
      { id: 'reverse_holofoil', display_name: 'Reverse Holofoil' },
    ],
  },
];

function orderDetail(overrides: Partial<OrderDetail> = {}): OrderDetail {
  const order: OrderDetail = {
    order_id: '83647',
    state: 'to_pick',
    accepted_at: 1765420932,
    delivery_mode: 'PICKUP',
    buyer_name: null,
    buyer_address: null,
    postage_option: null,
    total_price: '10.90',
    items_total_price: '10.90',
    listed_total_price: '13.00',
    unit_count: 3,
    lines: [
      {
        game: 'mtg',
        name: 'Sol Ring',
        set_code: 'cmr',
        set_name: 'Commander Legends',
        collector_number: '472',
        finish: 'normal',
        condition: 'NM',
        quantity: 2,
        price: '8.00',
        listed_price: '5.00',
      },
      {
        game: 'mtg',
        name: 'Elvish Aberration',
        set_code: 'a25',
        set_name: 'Masters 25',
        collector_number: '167',
        finish: 'foil',
        condition: 'NM',
        quantity: 1,
        price: '2.90',
        listed_price: '3.00',
      },
    ],
    units: [
      {
        game: 'mtg',
        sequence_number: 37,
        location: 'A0-37',
        current_location: 'A0-35',
        external_id: '58b26011-e103-45c4-a253-900f4e6b2eeb',
        name: 'Sol Ring',
        set_code: 'cmr',
        set_name: 'Commander Legends',
        collector_number: '472',
        finish: 'normal',
        condition: 'NM',
        price: '4.00',
        previous_card: {
          name: 'Llanowar Elves',
          set_code: 'dom',
          set_name: 'Dominaria',
          collector_number: '168',
          finish: 'normal',
          condition: 'NM',
        },
        next_card: {
          name: 'Sol Ring',
          set_code: 'cmr',
          set_name: 'Commander Legends',
          collector_number: '472',
          finish: 'normal',
          condition: 'NM',
        },
      },
      {
        game: 'mtg',
        sequence_number: 74,
        location: 'A0-74',
        current_location: 'A0-70',
        external_id: '58b26011-e103-45c4-a253-900f4e6b2eeb',
        name: 'Sol Ring',
        set_code: 'cmr',
        set_name: 'Commander Legends',
        collector_number: '472',
        finish: 'normal',
        condition: 'NM',
        price: '4.00',
        previous_card: {
          name: 'Brainstorm',
          set_code: 'ema',
          set_name: 'Eternal Masters',
          collector_number: '40',
          finish: 'normal',
          condition: 'NM',
        },
        next_card: null,
      },
      {
        game: 'mtg',
        sequence_number: 259,
        location: 'A2-59',
        current_location: 'A2-59',
        external_id: 'f0a51425-d796-48b8-b68c-bc21fb465c81',
        name: 'Elvish Aberration',
        set_code: 'a25',
        set_name: 'Masters 25',
        collector_number: '167',
        finish: 'foil',
        condition: 'NM',
        price: '2.90',
        previous_card: null,
        next_card: {
          name: 'Counterspell',
          set_code: 'mh2',
          set_name: 'Modern Horizons 2',
          collector_number: '267',
          finish: 'normal',
          condition: 'NM',
        },
      },
    ],
    ...overrides,
  };
  if (order.state === 'to_pick') {
    return order;
  }
  return {
    ...order,
    units: order.units.map((unit) => ({
      ...unit,
      location: null,
      current_location: null,
      previous_card: null,
      next_card: null,
    })),
  };
}

function renderOrderDetailPage() {
  return render(
    <MantineProvider>
      <Notifications />
      <GamesProvider initialGames={REGISTERED_GAMES}>
        <MemoryRouter initialEntries={['/orders/83647']}>
          <Routes>
            <Route
              path="/orders/:orderId"
              element={
                <>
                  <Link to="/orders/other">Next order</Link>
                  <OrderDetailPage />
                </>
              }
            />
            <Route path="/orders" element={<div>Orders list</div>} />
          </Routes>
        </MemoryRouter>
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('OrderDetailPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockImplementation(
      async ({ external_ids }) => ({
        images: external_ids.map((external_id) => ({
          external_id,
          image_urls: {
            small: `https://images.test/${external_id}-small`,
            normal: `https://images.test/${external_id}-normal`,
          },
        })),
      }),
    );
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  it('renders order meta and the pull sheet in location order', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    const fetchOrderLink = screen.getByRole('link', {
      name: 'View in FetchTCG',
    });
    expect(fetchOrderLink.getAttribute('href')).toBe(
      'https://www.fetchtcg.com/profile/sales/83647',
    );
    expect(fetchOrderLink.getAttribute('target')).toBe('_blank');
    expect(fetchOrderLink.getAttribute('rel')).toBe('noopener noreferrer');
    expect(fetchOrderLink.getAttribute('data-variant')).toBe('default');
    expect(screen.getByText('to pick')).toBeDefined();
    expect(screen.getByText('Total $10.90')).toBeDefined();
    expect(screen.getByText('Offered $10.90 · Listed $13.00')).toBeDefined();
    expect(screen.getByText('−16% vs list')).toBeDefined();
    expect(screen.queryByText('Offer')).toBeNull();
    expect(screen.getByText('Pull sheet')).toBeDefined();
    const summary = screen.getByRole('region', { name: 'Order summary' });
    expect(within(summary).getByText('to pick')).toBeDefined();
    expect(
      within(summary).getByText('Offered $10.90 · Listed $13.00'),
    ).toBeDefined();
    const pullSheet = screen.getByRole('region', { name: 'Pull sheet' });
    expect(
      within(pullSheet).getByRole('region', { name: 'Magic: The Gathering' }),
    ).toBeDefined();
    expect(
      within(pullSheet).getByRole('button', { name: 'Confirm pull' }),
    ).toBeDefined();

    // current locations render big with the insertion location struck through
    // beside them when they differ
    const locations = screen
      .getAllByText(/^A\d+-\d+$/)
      .map((element) => element.textContent);
    expect(locations).toEqual(['A0-35', 'A0-37', 'A0-70', 'A0-74', 'A2-59']);
    expect(screen.getAllByText('$4.00')).toHaveLength(2);
    expect(screen.getByText('$2.90')).toBeDefined();
    expect(screen.getAllByText('Sol Ring')).toHaveLength(2);
    expect(screen.getByText('A25 #167 · NM · Foil')).toBeDefined();
    expect(
      screen.getByText('Prev · Llanowar Elves · DOM #168 · NM · Normal'),
    ).toBeDefined();
    expect(
      screen.getByText('Next · Sol Ring · CMR #472 · NM · Normal'),
    ).toBeDefined();
    expect(
      screen.getByText('Prev · Brainstorm · EMA #40 · NM · Normal'),
    ).toBeDefined();
    expect(
      screen.getByText('Next · Counterspell · MH2 #267 · NM · Normal'),
    ).toBeDefined();
    expect(screen.getByRole('button', { name: 'Confirm pull' })).toBeDefined();

    const images = Array.from(
      document.querySelectorAll<HTMLImageElement>('img'),
    );
    await waitFor(() =>
      expect(images[0].src).toContain(
        '58b26011-e103-45c4-a253-900f4e6b2eeb-small',
      ),
    );
    expect(images).toHaveLength(3);
    expect(images.map((image) => image.src)).toEqual([
      'https://images.test/58b26011-e103-45c4-a253-900f4e6b2eeb-small',
      'https://images.test/58b26011-e103-45c4-a253-900f4e6b2eeb-small',
      'https://images.test/f0a51425-d796-48b8-b68c-bc21fb465c81-small',
    ]);
    expect(clientModule.apiClient.findCardImages).toHaveBeenCalledTimes(1);
    expect(clientModule.apiClient.findCardImages).toHaveBeenCalledWith({
      game: 'mtg',
      external_ids: [
        '58b26011-e103-45c4-a253-900f4e6b2eeb',
        'f0a51425-d796-48b8-b68c-bc21fb465c81',
      ],
    });
    expect(
      images.every((image) => image.getAttribute('loading') === 'lazy'),
    ).toBe(true);
    expect(
      images.every((image) => image.getAttribute('decoding') === 'async'),
    ).toBe(true);
    expect(
      images.every((image) => image.getAttribute('fetchpriority') === 'low'),
    ).toBe(true);
  });

  it('groups a mixed-game pull sheet under each registered game', async () => {
    const magicOrder = orderDetail();
    const pokemonUnit = {
      ...magicOrder.units[0],
      game: 'pokemon',
      sequence_number: 1,
      location: 'A0-1',
      current_location: 'A0-0',
      external_id: '283917',
      name: 'Abomasnow',
      set_code: 'lost-origin',
      collector_number: '043/196',
      finish: 'reverse_holofoil',
      next_card: null,
    };
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue({
      ...magicOrder,
      unit_count: magicOrder.unit_count + 1,
      units: [...magicOrder.units, pokemonUnit],
    });

    const { container } = renderOrderDetailPage();

    const pullSheet = await screen.findByRole('region', { name: 'Pull sheet' });
    expect(
      within(pullSheet).getByRole('region', { name: 'Magic: The Gathering' }),
    ).toBeDefined();
    const pokemonSection = within(pullSheet).getByRole('region', {
      name: 'Pokémon (EN)',
    });
    expect(within(pokemonSection).getByText('Abomasnow')).toBeDefined();
    expect(
      container.querySelector('img[src="https://images.test/283917-small"]'),
    ).not.toBeNull();
    expect(clientModule.apiClient.findCardImages).toHaveBeenCalledTimes(2);
    expect(clientModule.apiClient.findCardImages).toHaveBeenCalledWith({
      game: 'pokemon',
      external_ids: ['283917'],
    });
  });

  it('splits image lookups into batches of 100 identifiers', async () => {
    const detail = orderDetail();
    const units = Array.from({ length: 101 }, (_, index) => ({
      ...detail.units[0],
      sequence_number: index + 1,
      external_id: `card-${index}`,
    }));
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue({
      ...detail,
      units,
    });
    renderOrderDetailPage();
    await screen.findByText('Order 83647');
    await waitFor(() =>
      expect(clientModule.apiClient.findCardImages).toHaveBeenCalledTimes(2),
    );
    const calls = vi
      .mocked(clientModule.apiClient.findCardImages)
      .mock.calls.map(([request]) => request.external_ids);
    expect(calls.map((batch) => batch.length)).toEqual([100, 1]);
  });

  it('ignores image responses after navigating to another order', async () => {
    const user = userEvent.setup();
    let resolveFirstImages:
      | ((response: FindCardImagesResponse) => void)
      | undefined;
    const firstImages = new Promise<FindCardImagesResponse>((resolve) => {
      resolveFirstImages = resolve;
    });
    vi.spyOn(clientModule.apiClient, 'getOrder').mockImplementation(
      async (orderId) => ({
        ...orderDetail(),
        order_id: orderId,
        units: [{ ...orderDetail().units[0], external_id: `${orderId}-card` }],
      }),
    );
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockImplementation(
      async ({ external_ids }) =>
        external_ids[0] === '83647-card'
          ? firstImages
          : {
              images: [
                {
                  external_id: 'other-card',
                  image_urls: {
                    small: 'https://images.test/other',
                    normal: 'https://images.test/other',
                  },
                },
              ],
            },
    );

    renderOrderDetailPage();
    await waitFor(() =>
      expect(clientModule.apiClient.findCardImages).toHaveBeenCalled(),
    );
    expect(screen.queryByText('Order 83647')).toBeNull();
    await user.click(screen.getByRole('link', { name: 'Next order' }));
    expect(await screen.findByText('Order other')).toBeDefined();
    await waitFor(() =>
      expect(document.querySelector('img')?.getAttribute('src')).toBe(
        'https://images.test/other',
      ),
    );
    await act(async () => {
      resolveFirstImages?.({
        images: [
          {
            external_id: '83647-card',
            image_urls: {
              small: 'https://images.test/stale',
              normal: 'https://images.test/stale',
            },
          },
        ],
      });
    });
    expect(document.querySelector('img')?.getAttribute('src')).toBe(
      'https://images.test/other',
    );
  });

  it('shows the image placeholder when Catalog returns no image', async () => {
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockResolvedValue({
      images: [],
    });
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );

    renderOrderDetailPage();

    await screen.findByText('Order 83647');
    const image = document.querySelector<HTMLImageElement>('img');
    expect(image?.getAttribute('src')).toMatch(/^data:image\/svg\+xml/);
  });

  it('fails the order load when an image lookup fails', async () => {
    vi.spyOn(clientModule.apiClient, 'findCardImages').mockRejectedValue(
      new Error('Catalog unavailable'),
    );
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );
    renderOrderDetailPage();
    expect(await screen.findByText('Catalog unavailable')).toBeDefined();
    expect(screen.queryByText('Order 83647')).toBeNull();
    expect(
      screen.getByRole('button', { name: 'Back to orders' }),
    ).toBeDefined();
  });

  it('shows the image placeholder when an order image fails to load', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );

    renderOrderDetailPage();

    await screen.findByText('Order 83647');
    await waitFor(() =>
      expect(document.querySelector('img')?.getAttribute('src')).toContain(
        'https://images.test/',
      ),
    );
    const image = document.querySelector<HTMLImageElement>('img');
    fireEvent.error(image!);

    await waitFor(() =>
      expect(image?.getAttribute('src')).toMatch(/^data:image\/svg\+xml/),
    );
  });

  it('renders the buyer, address, and postage option', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({
        delivery_mode: 'DELIVERY',
        buyer_name: 'Mira Quasar (velvet-otter)',
        buyer_address: {
          line1: '7315 Marble Comet Drive',
          line2: 'Unit 3',
          suburb: 'Glintmere',
          city: 'Cloudmere',
          post_code: '0000',
          country: 'ZZ',
        },
        postage_option: 'Economy Tracked',
      }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Mira Quasar (velvet-otter)')).toBeDefined();
    const delivery = screen.getByRole('region', { name: 'Delivery' });
    expect(
      within(delivery).getByText('Mira Quasar (velvet-otter)'),
    ).toBeDefined();
    expect(screen.getByText('7315 Marble Comet Drive')).toBeDefined();
    expect(screen.getByText('Unit 3')).toBeDefined();
    expect(screen.getByText('Glintmere, Cloudmere 0000')).toBeDefined();
    expect(screen.getByText('ZZ')).toBeDefined();
    expect(screen.getByText('Economy Tracked')).toBeDefined();
  });

  it('falls back to the delivery mode when there is no postage option', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Pickup')).toBeDefined();
    expect(screen.queryByText('7315 Marble Comet Drive')).toBeNull();
  });

  it('starts pull confirmation and polls until the order is fulfilled', async () => {
    const user = userEvent.setup();
    vi.spyOn(clientModule.apiClient, 'getOrder')
      .mockResolvedValueOnce(orderDetail())
      .mockResolvedValueOnce(orderDetail({ state: 'fulfilling' }))
      .mockResolvedValue(orderDetail({ state: 'fulfilled' }));
    vi.spyOn(clientModule.apiClient, 'confirmOrder').mockResolvedValue();

    renderOrderDetailPage();
    await screen.findByText('Order 83647');

    await user.click(screen.getByRole('button', { name: 'Confirm pull' }));
    const dialog = await screen.findByRole('dialog');
    expect(
      within(dialog).getByText(/cards.*as pulled/, { exact: false }),
    ).toBeDefined();

    await user.click(within(dialog).getByRole('button', { name: 'Confirm' }));

    await waitFor(() => {
      expect(clientModule.apiClient.confirmOrder).toHaveBeenCalledWith('83647');
    });
    expect(clientModule.apiClient.getOrder).toHaveBeenCalledTimes(2);
    expect(await screen.findByText('Pull confirmation started')).toBeDefined();
    expect(screen.getByText(/Pull confirmation is processing/)).toBeDefined();

    expect(
      await screen.findByText('fulfilled', {}, { timeout: 4000 }),
    ).toBeDefined();
    expect(clientModule.apiClient.getOrder).toHaveBeenCalledTimes(3);
    expect(clientModule.apiClient.findCardImages).toHaveBeenCalledTimes(1);
    expect(screen.queryByText('Pull confirmation started')).toBeDefined();
    expect(screen.getByText('Cards')).toBeDefined();
    expect(screen.queryByText('Pull sheet')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();

    // fulfilled orders retain cards without physical location information
    expect(screen.getAllByText('Sol Ring').length).toBeGreaterThan(0);
    expect(screen.queryAllByText(/^A\d+-\d+$/)).toHaveLength(0);
    expect(screen.queryByText(/^Prev ·/)).toBeNull();
    expect(screen.queryByText(/^Next ·/)).toBeNull();
  });

  it('shows allocated cards without locations while fulfilling', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'fulfilling' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('fulfilling')).toBeDefined();
    expect(screen.getByText(/Pull confirmation is processing/)).toBeDefined();
    expect(screen.queryByText(/^Prev ·/)).toBeNull();
    expect(screen.queryAllByText(/^A\d+-\d+$/)).toHaveLength(0);
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();
  });

  it('renders neutral external actions in the right column for a fulfilled order', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'fulfilled' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    const actions = screen.getByRole('region', { name: 'Order actions' });
    const fetchOrderLink = within(actions).getByRole('link', {
      name: 'View in FetchTCG',
    });
    expect(fetchOrderLink.getAttribute('data-variant')).toBe('default');
    const courierLink = within(actions).getByRole('link', {
      name: 'Book a courier',
    });
    expect(courierLink.getAttribute('href')).toBe(
      'https://www.trademe.co.nz/a/marketplace/book-courier/select',
    );
    expect(courierLink.getAttribute('target')).toBe('_blank');
    expect(courierLink.getAttribute('rel')).toBe('noopener noreferrer');
    expect(courierLink.getAttribute('data-variant')).toBe('default');
    expect(within(actions).getByText('Order actions')).toBeDefined();
    expect(
      screen
        .getByRole('button', { name: 'Back to orders' })
        .getAttribute('data-variant'),
    ).toBe('subtle');
  });

  it('does not offer courier booking before an order is fulfilled', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'to_pick' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    expect(screen.queryByRole('link', { name: 'Book a courier' })).toBeNull();
  });

  it('surfaces confirm failures and stays on the pull sheet', async () => {
    const user = userEvent.setup();
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );
    vi.spyOn(clientModule.apiClient, 'confirmOrder').mockRejectedValue(
      new Error('order is not ready to pick'),
    );

    renderOrderDetailPage();
    await screen.findByText('Order 83647');

    await user.click(screen.getByRole('button', { name: 'Confirm pull' }));
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Confirm' }));

    expect(await screen.findByText('order is not ready to pick')).toBeDefined();
    expect(screen.getByText('Pull sheet')).toBeDefined();
    expect(screen.getByRole('button', { name: 'Confirm pull' })).toBeDefined();
  });

  it('surfaces a detail refresh failure after confirmation acceptance', async () => {
    const user = userEvent.setup();
    vi.spyOn(clientModule.apiClient, 'getOrder')
      .mockResolvedValueOnce(orderDetail())
      .mockRejectedValueOnce(new Error('refresh failed'));
    vi.spyOn(clientModule.apiClient, 'confirmOrder').mockResolvedValue();

    renderOrderDetailPage();
    await screen.findByText('Order 83647');

    await user.click(screen.getByRole('button', { name: 'Confirm pull' }));
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Confirm' }));

    expect(await screen.findByText('refresh failed')).toBeDefined();
    expect(screen.getByText('Pull sheet')).toBeDefined();
    expect(screen.getByRole('button', { name: 'Confirm pull' })).toBeDefined();
    expect(clientModule.apiClient.findCardImages).toHaveBeenCalledTimes(1);
  });

  it('omits the vs-list badge when the offer matches list', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({
        items_total_price: '8.50',
        listed_total_price: '8.50',
        lines: [
          {
            game: 'mtg',
            name: 'Hellkite Tyrant',
            set_code: 'gtc',
            set_name: 'Gatecrash',
            collector_number: '94',
            finish: 'normal',
            condition: 'NM',
            quantity: 1,
            price: '8.50',
            listed_price: '8.50',
          },
        ],
        units: [
          {
            game: 'mtg',
            sequence_number: 1,
            location: 'A0-1',
            current_location: 'A0-1',
            external_id: '0bc3401f-935b-45ce-b1e6-300a5d9dfd4f',
            name: 'Hellkite Tyrant',
            set_code: 'gtc',
            set_name: 'Gatecrash',
            collector_number: '94',
            finish: 'normal',
            condition: 'NM',
            price: '8.50',
            previous_card: null,
            next_card: null,
          },
        ],
      }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    expect(screen.getByText('Offered $8.50 · Listed $8.50')).toBeDefined();
    expect(screen.queryByText(/vs list/)).toBeNull();
  });

  it('renders a non-pickable order without a confirm button', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'awaiting_payment' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    expect(screen.getByText('awaiting payment')).toBeDefined();
    expect(screen.getByText('Cards')).toBeDefined();
    expect(screen.queryByText('Pull sheet')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();
    expect(screen.queryAllByText(/^A\d+-\d+$/)).toHaveLength(0);
    expect(document.querySelectorAll('img')).toHaveLength(3);
  });

  it('renders a voiding order without a confirm pull action', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'voiding' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    expect(screen.getByText('voiding')).toBeDefined();
    expect(screen.getByText('Cards')).toBeDefined();
    expect(screen.queryByText('Pull sheet')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();
  });

  it('renders a reserving order as active work without a confirm pull action', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'reserving' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    expect(screen.getByText('reserving')).toBeDefined();
    expect(screen.queryByText('Pull sheet')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();
    expect(screen.queryAllByText(/^A\d+-\d+$/)).toHaveLength(0);
  });

  it('renders thumbnails for voided orders', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'voided' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Order 83647')).toBeDefined();
    expect(screen.getByText('voided')).toBeDefined();
    expect(document.querySelectorAll('img')).toHaveLength(3);
  });

  it('uses a neutral fallback when a thumbnail fails to load', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail(),
    );

    renderOrderDetailPage();

    await screen.findByText('Order 83647');
    await waitFor(() =>
      expect(document.querySelector('img')?.getAttribute('src')).toContain(
        'https://images.test/',
      ),
    );
    fireEvent.error(document.querySelector('img')!);

    await waitFor(() => {
      expect(document.querySelector('img')?.getAttribute('src')).toContain(
        'data:image/svg+xml',
      );
    });
  });

  it('shows an error with a way back when the order fails to load', async () => {
    const user = userEvent.setup();
    vi.spyOn(clientModule.apiClient, 'getOrder').mockRejectedValue(
      new Error('Not Found'),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Not Found')).toBeDefined();
    await user.click(screen.getByRole('button', { name: 'Back to orders' }));
    await waitFor(() => {
      expect(screen.getByText('Orders list')).toBeDefined();
    });
  });
});
