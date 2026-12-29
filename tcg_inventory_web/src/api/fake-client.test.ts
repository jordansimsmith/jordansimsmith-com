import { describe, expect, it, vi } from 'vitest';
import { createFakeClient } from './fake-client';

describe('createFakeClient', () => {
  it('provides one fictional game with all intake workflows', async () => {
    const client = createFakeClient();
    const { games } = await client.getGames();
    expect(games).toHaveLength(1);
    expect(games[0]).toMatchObject({
      id: 'starfall',
      scanning_enabled: true,
      csv_import_enabled: true,
      sifting_enabled: true,
      default_sift_price_threshold: '0.30',
    });
  });

  it('updates inventory and preserves client isolation', async () => {
    const client = createFakeClient();
    const other = createFakeClient();
    const { skus } = await client.findSkus({ game: 'starfall' });
    const sku = skus[0];
    const { units } = await client.findUnits({ sku_id: sku.sku_id });
    const unit = units.find((candidate) => candidate.status === 'in_stock')!;
    await client.deleteUnit(sku.sku_id, unit.sequence_number);
    expect(
      (await client.findUnits({ sku_id: sku.sku_id })).units,
    ).not.toContainEqual(unit);
    expect(
      (await other.findSkus({ game: 'starfall' })).skus.length,
    ).toBeGreaterThan(0);
  });

  it('creates a sift from an uploaded file', async () => {
    const client = createFakeClient();
    const { sift_id } = await client.createSift(
      'operation',
      'starfall',
      'demo.csv',
      '',
      '0.25',
    );
    expect(await client.getSift(sift_id)).toMatchObject({
      game: 'starfall',
      filename: 'demo.csv',
    });
  });

  it('confirms an import and adds the kept cards to inventory', async () => {
    vi.useFakeTimers();
    try {
      const client = createFakeClient();
      const { import_id } = await client.createImport(
        'operation',
        'starfall',
        'demo.csv',
        '',
      );
      await vi.advanceTimersByTimeAsync(3000);
      expect((await client.getImport(import_id)).status).toBe('review');
      await client.confirmImport(import_id);
      await client.getImport(import_id);
      const confirmed = await client.getImport(import_id);
      expect(confirmed.status).toBe('confirmed');
      expect(confirmed.placement_instructions?.length).toBeGreaterThan(0);
    } finally {
      vi.useRealTimers();
    }
  });

  it('identifies and confirms a scan into an import', async () => {
    vi.useFakeTimers();
    try {
      const client = createFakeClient();
      const { scan_id } = await client.createScan({
        game: 'starfall',
        condition: 'NM',
        finish: 'normal',
        files: [{ filename: '001.jpg', size_bytes: 4 }],
      });
      await client.getScan(scan_id);
      await client.identifyScan(scan_id);
      await vi.advanceTimersByTimeAsync(1000);
      const scan = await client.getScan(scan_id);
      expect(scan.status).toBe('reviewing');
      await client.confirmScan(scan_id, {
        rows: scan.rows.map((row) => ({
          scan_position: row.scan_position,
          external_id: row.suggestions[0].card.external_id,
        })),
      });
      const confirmed = await client.getScan(scan_id);
      expect(confirmed.status).toBe('confirmed');
      expect((await client.getImport(confirmed.import_id!)).game).toBe(
        'starfall',
      );
    } finally {
      vi.useRealTimers();
    }
  });

  it('confirms a pull and updates the order state', async () => {
    vi.useFakeTimers();
    try {
      const client = createFakeClient();
      const { orders } = await client.findOrders();
      const order = orders.find((candidate) => candidate.state === 'to_pick')!;
      await client.confirmOrder(order.order_id);
      expect((await client.getOrder(order.order_id)).state).toBe(
        'confirming_pull',
      );
      await vi.advanceTimersByTimeAsync(500);
      expect((await client.getOrder(order.order_id)).state).toBe('picked');
    } finally {
      vi.useRealTimers();
    }
  });

  it.each([
    ['DELIVERY', ' 000NzTrack ', '000NzTrack'],
    ['PICKUP', undefined, null],
  ] as const)(
    'fulfills a picked %s order and retains its tracking number',
    async (deliveryMode, input, reference) => {
      vi.useFakeTimers();
      try {
        const client = createFakeClient();
        const { orders } = await client.findOrders();
        const order = orders.find(
          (candidate) =>
            candidate.state === 'to_pick' &&
            candidate.delivery_mode === deliveryMode,
        )!;
        await client.confirmOrder(order.order_id);
        await vi.advanceTimersByTimeAsync(500);

        await client.fulfillOrder(order.order_id, input);
        expect(await client.getOrder(order.order_id)).toMatchObject({
          state: 'fulfilling',
          tracking_number: reference,
        });
        await vi.advanceTimersByTimeAsync(500);
        expect(await client.getOrder(order.order_id)).toMatchObject({
          state: 'fulfilled',
          tracking_number: reference,
        });
        await expect(
          client.fulfillOrder(order.order_id, input),
        ).rejects.toThrow('order is not ready to fulfill');
      } finally {
        vi.useRealTimers();
      }
    },
  );
});
