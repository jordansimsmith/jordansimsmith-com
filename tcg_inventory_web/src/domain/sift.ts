import type { SiftDetail, SiftRow } from '../api/client';

export type SiftCardState = 'pull' | 'review' | 'excluded';

export type SiftEntry =
  | { type: 'card'; row: SiftRow; state: SiftCardState }
  | { type: 'skip'; fromPosition: number; throughPosition: number };

export function getSiftView(
  sift: Pick<SiftDetail, 'rows' | 'row_count' | 'price_threshold'>,
  showAll: boolean,
) {
  const threshold = Number(sift.price_threshold);
  const counts = { matching: 0, excluded: 0, unpriced: 0 };
  const entries: SiftEntry[] = [];
  let previousPosition = 0;

  for (const row of sift.rows) {
    const state: SiftCardState =
      row.purchase_price === null
        ? 'review'
        : Number(row.purchase_price) >= threshold
          ? 'pull'
          : 'excluded';
    if (state === 'pull') counts.matching += 1;
    if (state === 'review') counts.unpriced += 1;
    if (state === 'excluded') counts.excluded += 1;

    if (!showAll && state === 'excluded') continue;

    if (!showAll && row.position > previousPosition + 1) {
      entries.push({
        type: 'skip',
        fromPosition: previousPosition + 1,
        throughPosition: row.position - 1,
      });
    }
    entries.push({ type: 'card', row, state });
    previousPosition = row.position;
  }

  if (!showAll && previousPosition < sift.row_count) {
    entries.push({
      type: 'skip',
      fromPosition: previousPosition + 1,
      throughPosition: sift.row_count,
    });
  }

  return { counts, entries };
}
