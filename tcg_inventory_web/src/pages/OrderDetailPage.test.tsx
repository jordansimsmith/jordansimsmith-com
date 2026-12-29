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
import { Notifications, notifications } from '@mantine/notifications';
import { Link, MemoryRouter, Routes, Route } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { OrderDetailPage } from './OrderDetailPage';
import { GamesProvider } from '../GamesProvider';
import * as clientModule from '../api/client';
import type { Game, OrderDetail } from '../api/client';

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

function orderDetail(overrides: Partial<OrderDetail> = {}): OrderDetail {
  const order: OrderDetail = {
    order_id: '83647',
    state: 'to_pick',
    accepted_at: 1765420932,
    delivery_mode: 'PICKUP',
    buyer_name: null,
    buyer_address: null,
    postage_option: null,
    tracking_number: null,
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
        image_urls: {
          small:
            'https://images.test/58b26011-e103-45c4-a253-900f4e6b2eeb-small',
          normal:
            'https://images.test/58b26011-e103-45c4-a253-900f4e6b2eeb-normal',
        },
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
        image_urls: {
          small:
            'https://images.test/58b26011-e103-45c4-a253-900f4e6b2eeb-small',
          normal:
            'https://images.test/58b26011-e103-45c4-a253-900f4e6b2eeb-normal',
        },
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
        image_urls: {
          small:
            'https://images.test/f0a51425-d796-48b8-b68c-bc21fb465c81-small',
          normal:
            'https://images.test/f0a51425-d796-48b8-b68c-bc21fb465c81-normal',
        },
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
  });

  afterEach(() => {
    cleanup();
    notifications.clean();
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
      image_urls: {
        small: 'https://images.test/283917-small',
        normal: 'https://images.test/283917-normal',
      },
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
  });

  it('ignores a delayed order response after navigating to another order', async () => {
    const user = userEvent.setup();
    let resolveFirstOrder!: (response: OrderDetail) => void;
    const firstOrder = new Promise<OrderDetail>((resolve) => {
      resolveFirstOrder = resolve;
    });
    const otherOrder = orderDetail({ order_id: 'other' });
    otherOrder.units[0].image_urls = {
      small: 'https://images.test/other',
      normal: 'https://images.test/other',
    };
    const getOrder = vi
      .spyOn(clientModule.apiClient, 'getOrder')
      .mockImplementation(async (orderId) =>
        orderId === '83647' ? firstOrder : otherOrder,
      );

    renderOrderDetailPage();
    await waitFor(() => expect(getOrder).toHaveBeenCalledWith('83647'));
    await user.click(screen.getByRole('link', { name: 'Next order' }));
    expect(await screen.findByText('Order other')).toBeDefined();
    await act(async () => resolveFirstOrder(orderDetail()));

    expect(screen.queryByText('Order 83647')).toBeNull();
    expect(document.querySelector('img')?.getAttribute('src')).toBe(
      'https://images.test/other',
    );
  });

  it('shows the image placeholder when the order response has no image', async () => {
    const detail = orderDetail();
    detail.units[0].image_urls = { small: null, normal: null };
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(detail);

    renderOrderDetailPage();

    await screen.findByText('Order 83647');
    expect(document.querySelector('img')?.getAttribute('src')).toMatch(
      /^data:image\/svg\+xml/,
    );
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
    const address =
      '7315 Marble Comet Drive\nUnit 3\nGlintmere, Cloudmere 0000\nZZ';
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({
        delivery_mode: 'DELIVERY',
        buyer_name: 'Mira Quasar (velvet-otter)',
        buyer_address: address,
        postage_option: 'Economy Tracked',
      }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('Mira Quasar (velvet-otter)')).toBeDefined();
    const delivery = screen.getByRole('region', { name: 'Delivery' });
    expect(
      within(delivery).getByText('Mira Quasar (velvet-otter)'),
    ).toBeDefined();
    expect(
      within(delivery).getByText(/7315 Marble Comet Drive/).textContent,
    ).toBe(address);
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

  it('starts pull confirmation and polls until the order is picked', async () => {
    const user = userEvent.setup();
    const picked = orderDetail({ state: 'picked' });
    picked.units[0].image_urls.small = 'https://images.test/refreshed';
    vi.spyOn(clientModule.apiClient, 'getOrder')
      .mockResolvedValueOnce(orderDetail())
      .mockResolvedValueOnce(orderDetail({ state: 'confirming_pull' }))
      .mockResolvedValue(picked);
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
      await screen.findByText('picked', {}, { timeout: 4000 }),
    ).toBeDefined();
    expect(clientModule.apiClient.getOrder).toHaveBeenCalledTimes(3);
    expect(document.querySelector('img')?.getAttribute('src')).toBe(
      'https://images.test/refreshed',
    );
    expect(screen.queryByText('Pull confirmation started')).toBeDefined();
    expect(screen.getByText('Cards')).toBeDefined();
    expect(screen.queryByText('Pull sheet')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();

    // picked orders retain cards without physical location information
    expect(screen.getAllByText('Sol Ring').length).toBeGreaterThan(0);
    expect(screen.queryAllByText(/^A\d+-\d+$/)).toHaveLength(0);
    expect(screen.queryByText(/^Prev ·/)).toBeNull();
    expect(screen.queryByText(/^Next ·/)).toBeNull();
  });

  it('shows allocated cards without locations during pull confirmation', async () => {
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'confirming_pull' }),
    );

    renderOrderDetailPage();

    expect(await screen.findByText('confirming pull')).toBeDefined();
    expect(screen.getByText(/Pull confirmation is processing/)).toBeDefined();
    expect(screen.queryByText(/^Prev ·/)).toBeNull();
    expect(screen.queryAllByText(/^A\d+-\d+$/)).toHaveLength(0);
    expect(screen.queryByRole('button', { name: 'Confirm pull' })).toBeNull();
  });

  it.each(['picked', 'fulfilled'] as const)(
    'renders external actions for courier orders in %s',
    async (state) => {
      vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
        orderDetail({ state, delivery_mode: 'DELIVERY' }),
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
    },
  );

  it.each(['to_pick', 'picked'] as const)(
    'hides courier booking for pickup in %s',
    async (state) => {
      vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
        orderDetail({ state }),
      );

      renderOrderDetailPage();

      expect(await screen.findByText('Order 83647')).toBeDefined();
      expect(screen.queryByRole('link', { name: 'Book a courier' })).toBeNull();
    },
  );

  it('sends the courier reference and polls until fulfillment completes', async () => {
    vi.useFakeTimers();
    const picked = orderDetail({ state: 'picked', delivery_mode: 'DELIVERY' });
    const pending = {
      ...picked,
      state: 'fulfilling',
      tracking_number: '000NzTrack',
    } as const;
    const getOrder = vi
      .spyOn(clientModule.apiClient, 'getOrder')
      .mockResolvedValueOnce(picked)
      .mockResolvedValueOnce(pending)
      .mockResolvedValue({ ...pending, state: 'fulfilled' });
    const fulfillOrder = vi
      .spyOn(clientModule.apiClient, 'fulfillOrder')
      .mockResolvedValue();
    renderOrderDetailPage();
    await act(async () => {});

    expect(
      screen.queryByRole('textbox', { name: 'Tracking number' }),
    ).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Add tracking' }));
    await act(() => vi.advanceTimersByTimeAsync(300));
    const dialog = screen.getByRole('dialog', { name: 'Send tracking' });
    const submit = within(dialog).getByRole('button', {
      name: 'Send tracking',
    });
    expect((submit as HTMLButtonElement).disabled).toBe(true);
    fireEvent.change(
      within(dialog).getByRole('textbox', { name: 'Tracking number' }),
      {
        target: { value: '  000NzTrack  ' },
      },
    );
    await act(async () => {
      fireEvent.click(submit);
    });
    expect(fulfillOrder).toHaveBeenCalledExactlyOnceWith('83647', '000NzTrack');
    expect(screen.getByText('fulfilling')).toBeDefined();
    expect(screen.queryByRole('button', { name: 'Add tracking' })).toBeNull();

    await act(() => vi.advanceTimersByTimeAsync(2000));
    expect(screen.queryByRole('dialog', { name: 'Send tracking' })).toBeNull();
    expect(screen.getByText('Tracking number: 000NzTrack')).toBeDefined();
    await act(() => vi.advanceTimersByTimeAsync(2000));
    expect(screen.getByText('fulfilled')).toBeDefined();
    expect(screen.getByText('Tracking number: 000NzTrack')).toBeDefined();
    expect(screen.queryByRole('link', { name: 'Book a courier' })).toBeNull();

    await act(() => vi.advanceTimersByTimeAsync(4000));
    expect(getOrder).toHaveBeenCalledTimes(3);
  });

  it('closes the courier dialog without submitting when cancelled', async () => {
    const user = userEvent.setup();
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'picked', delivery_mode: 'DELIVERY' }),
    );
    const fulfillOrder = vi
      .spyOn(clientModule.apiClient, 'fulfillOrder')
      .mockResolvedValue();
    renderOrderDetailPage();

    const addTracking = await screen.findByRole('button', {
      name: 'Add tracking',
    });
    await user.click(addTracking);
    const dialog = await screen.findByRole('dialog', { name: 'Send tracking' });
    await user.type(
      within(dialog).getByRole('textbox', { name: 'Tracking number' }),
      '000NzTrack',
    );
    await user.click(within(dialog).getByRole('button', { name: 'Cancel' }));

    await waitFor(() => {
      expect(
        screen.queryByRole('dialog', { name: 'Send tracking' }),
      ).toBeNull();
    });
    expect(fulfillOrder).not.toHaveBeenCalled();
    await user.click(addTracking);
    const tracking = await screen.findByRole('textbox', {
      name: 'Tracking number',
    });
    expect((tracking as HTMLInputElement).value).toBe('');
  });

  it('marks a picked pickup collected without offering courier controls', async () => {
    const user = userEvent.setup();
    vi.spyOn(clientModule.apiClient, 'getOrder').mockResolvedValue(
      orderDetail({ state: 'picked' }),
    );
    const fulfillOrder = vi
      .spyOn(clientModule.apiClient, 'fulfillOrder')
      .mockResolvedValue();
    renderOrderDetailPage();

    const collected = await screen.findByRole('button', {
      name: 'Mark collected',
    });
    expect(
      screen.queryByRole('textbox', { name: 'Tracking number' }),
    ).toBeNull();
    expect(screen.queryByRole('button', { name: 'Add tracking' })).toBeNull();
    expect(screen.queryByRole('link', { name: 'Book a courier' })).toBeNull();
    await user.click(collected);
    expect(fulfillOrder).toHaveBeenCalledExactlyOnceWith('83647', undefined);
    expect(screen.getByText('fulfilling')).toBeDefined();
    expect(screen.queryByRole('button', { name: 'Mark collected' })).toBeNull();
  });

  it.each(['picked', 'fulfilling'] as const)(
    'refreshes after a failed courier submission and follows the %s state',
    async (state) => {
      const user = userEvent.setup();
      const picked = orderDetail({
        state: 'picked',
        delivery_mode: 'DELIVERY',
      });
      vi.spyOn(clientModule.apiClient, 'getOrder')
        .mockResolvedValueOnce(picked)
        .mockResolvedValue({ ...picked, state });
      vi.spyOn(clientModule.apiClient, 'fulfillOrder').mockRejectedValue(
        new Error('Fulfillment request failed'),
      );
      renderOrderDetailPage();

      await user.click(
        await screen.findByRole('button', { name: 'Add tracking' }),
      );
      const dialog = await screen.findByRole('dialog', {
        name: 'Send tracking',
      });
      const tracking = within(dialog).getByRole('textbox', {
        name: 'Tracking number',
      });
      await user.type(tracking, '000NzTrack');
      await user.click(
        within(dialog).getByRole('button', { name: 'Send tracking' }),
      );

      expect(
        await screen.findByText('Fulfillment request failed'),
      ).toBeDefined();
      expect(await screen.findByText(state)).toBeDefined();
      if (state === 'picked') {
        expect(within(dialog).getByDisplayValue('000NzTrack')).toBeDefined();
      } else {
        expect(
          screen.queryByRole('button', { name: 'Add tracking' }),
        ).toBeNull();
        await waitFor(() => {
          expect(
            screen.queryByRole('dialog', { name: 'Send tracking' }),
          ).toBeNull();
        });
      }
    },
  );

  it('stops polling when leaving an order opened during fulfillment', async () => {
    vi.useFakeTimers();
    const getOrder = vi
      .spyOn(clientModule.apiClient, 'getOrder')
      .mockResolvedValue(
        orderDetail({
          state: 'fulfilling',
          delivery_mode: 'DELIVERY',
          tracking_number: '000NzTrack',
        }),
      );
    const page = renderOrderDetailPage();
    await act(async () => {});
    expect(screen.getByText('Tracking number: 000NzTrack')).toBeDefined();

    await act(() => vi.advanceTimersByTimeAsync(2000));
    expect(getOrder).toHaveBeenCalledTimes(2);
    page.unmount();
    await act(() => vi.advanceTimersByTimeAsync(4000));
    expect(getOrder).toHaveBeenCalledTimes(2);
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
            image_urls: {
              small:
                'https://images.test/0bc3401f-935b-45ce-b1e6-300a5d9dfd4f-small',
              normal:
                'https://images.test/0bc3401f-935b-45ce-b1e6-300a5d9dfd4f-normal',
            },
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
