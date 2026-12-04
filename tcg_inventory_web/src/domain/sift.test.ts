import { describe, expect, it } from 'vitest';
import type { SiftDetail } from '../api/client';
import { getSiftView } from './sift';

function createSift(prices: (string | null)[]) {
  return {
    price_threshold: '0.25',
    row_count: prices.length,
    rows: prices.map((purchase_price, index) => ({
      position: index + 1,
      name: `Card ${index + 1}`,
      set_code: 'dom',
      set_name: 'Dominaria',
      collector_number: String(index + 1),
      finish: 'normal',
      external_id: `card-${index + 1}`,
      purchase_price,
      image_urls: { small: null, normal: null },
    })),
  } satisfies Pick<SiftDetail, 'rows' | 'row_count' | 'price_threshold'>;
}

describe('getSiftView', () => {
  it('compares prices numerically and inclusively without rounding away precision', () => {
    // arrange
    const sift = createSift(['2', '10', '10.000', '9.999', '10.01', null]);
    sift.price_threshold = '10';

    // act
    const view = getSiftView(sift, false);

    // assert
    expect(view.counts).toEqual({ matching: 3, excluded: 2, unpriced: 1 });
    expect(
      view.entries
        .filter((entry) => entry.type === 'card')
        .map((entry) => entry.row.position),
    ).toEqual([2, 3, 5, 6]);
    expect(view.entries[view.entries.length - 1]).toMatchObject({
      type: 'card',
      state: 'review',
    });
  });

  it('combines excluded runs into initial intermediate and final skip instructions', () => {
    // arrange
    const sift = createSift([
      '0.1',
      '0.2',
      '0.25',
      '1',
      '0.01',
      '0.24',
      '0.249',
      null,
      '0.1',
    ]);

    // act
    const view = getSiftView(sift, false);

    // assert
    expect(view.entries).toEqual([
      { type: 'skip', fromPosition: 1, throughPosition: 2 },
      { type: 'card', row: sift.rows[2], state: 'pull' },
      { type: 'card', row: sift.rows[3], state: 'pull' },
      { type: 'skip', fromPosition: 5, throughPosition: 7 },
      { type: 'card', row: sift.rows[7], state: 'review' },
      { type: 'skip', fromPosition: 9, throughPosition: 9 },
    ]);
    expect(view.counts).toEqual({ matching: 2, excluded: 6, unpriced: 1 });
  });

  it('shows every card in place without skips when show all is enabled', () => {
    // arrange
    const sift = createSift(['0.1', '0.25', null, '0.01']);
    const original = structuredClone(sift);

    // act
    const filtered = getSiftView(sift, false);
    const complete = getSiftView(sift, true);

    // assert
    expect(complete.entries).toEqual([
      { type: 'card', row: sift.rows[0], state: 'excluded' },
      { type: 'card', row: sift.rows[1], state: 'pull' },
      { type: 'card', row: sift.rows[2], state: 'review' },
      { type: 'card', row: sift.rows[3], state: 'excluded' },
    ]);
    expect(complete.counts).toEqual(filtered.counts);
    expect(sift).toEqual(original);
  });

  it('skips the entire stack when every card is below the threshold', () => {
    // arrange
    const sift = createSift(['0', '0.1', '0.24']);

    // act
    const view = getSiftView(sift, false);

    // assert
    expect(view.entries).toEqual([
      { type: 'skip', fromPosition: 1, throughPosition: 3 },
    ]);
    expect(view.counts).toEqual({ matching: 0, excluded: 3, unpriced: 0 });
  });

  it('retains every card without zero length skips when all cards qualify', () => {
    // arrange
    const sift = createSift(['0.25', '0.5', null]);

    // act
    const view = getSiftView(sift, false);

    // assert
    expect(view.entries.map((entry) => entry.type)).toEqual([
      'card',
      'card',
      'card',
    ]);
    expect(view.counts).toEqual({ matching: 2, excluded: 0, unpriced: 1 });
  });
});
