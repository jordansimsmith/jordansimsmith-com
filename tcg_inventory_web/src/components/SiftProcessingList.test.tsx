import { cleanup, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import type { Game, SiftDetail } from '../api/client';
import { createFakeClient } from '../api/fake-client';
import { GamesProvider } from '../GamesProvider';
import { SiftProcessingList } from './SiftProcessingList';

let games: Game[];
let sift: SiftDetail;

function renderList() {
  return render(
    <MantineProvider>
      <GamesProvider initialGames={games}>
        <SiftProcessingList sift={sift} />
      </GamesProvider>
    </MantineProvider>,
  );
}

describe('SiftProcessingList', () => {
  beforeEach(async () => {
    // arrange
    const fake = createFakeClient();
    games = (await fake.getGames()).games;
    sift = await fake.getSift('fake-sift-2');
  });

  afterEach(() => {
    cleanup();
  });

  it('shows matching and unpriced cards with the complete counts and skip instructions', () => {
    // arrange
    sift.rows[1].purchase_price = '0.3';

    // act
    renderList();

    // assert
    expect(
      (screen.getByRole('switch', { name: 'Show all' }) as HTMLInputElement)
        .checked,
    ).toBe(false);
    expect(screen.getByText('3 to pull')).toBeDefined();
    expect(screen.getByText('26 excluded')).toBeDefined();
    expect(screen.getByText('1 unpriced')).toBeDefined();
    const list = screen.getByRole('list', { name: 'Sift cards' });
    expect(within(list).getAllByRole('listitem')).toHaveLength(7);
    expect(screen.getAllByText('Skip 1 card')).toHaveLength(2);
    expect(screen.getByText('Skip 24 cards')).toBeDefined();
    expect(screen.getByText('Positions 7–30')).toBeDefined();
    expect(screen.queryByText('Reflect')).toBeNull();
    const opt = screen.getByRole('listitem', { name: 'Card 2: Glimpse' });
    expect(within(opt).getByText('Pull')).toBeDefined();
    expect(within(opt).getByText('USD 0.30')).toBeDefined();
    expect(within(opt).getByText('Starfall Set 25')).toBeDefined();
    expect(within(opt).getByText('DOM#60 · Normal')).toBeDefined();
    expect(screen.getByText('DOM#168 · Foil')).toBeDefined();
    const review = screen.getByRole('listitem', {
      name: 'Card 6: Mystic Reef',
    });
    expect(within(review).getByText('Review')).toBeDefined();
    expect(within(review).getByText('Price unavailable')).toBeDefined();
    const image = opt.querySelector('img')!;
    expect(image.getAttribute('src')).toBe(sift.rows[1].image_urls.small);
    expect(image.getAttribute('loading')).toBe('lazy');
    expect(image.getAttribute('decoding')).toBe('async');
  });

  it('reveals excluded rows in physical order and removes skips without changing counts', async () => {
    // arrange
    const user = userEvent.setup();
    renderList();

    // act
    await user.click(screen.getByRole('switch', { name: 'Show all' }));

    const cards = within(
      screen.getByRole('list', { name: 'Sift cards' }),
    ).getAllByRole('listitem');
    // assert
    expect(cards).toHaveLength(30);
    expect(cards.map((card) => card.getAttribute('aria-label'))).toEqual(
      sift.rows.map((row) => `Card ${row.position}: ${row.name}`),
    );
    expect(within(cards[0]).getByText('Excluded')).toBeDefined();
    expect(screen.queryByText(/Skip \d+ cards?/)).toBeNull();
    expect(screen.getByText('3 to pull')).toBeDefined();

    await user.click(screen.getByRole('switch', { name: 'Show all' }));

    expect(screen.queryByText('Reflect')).toBeNull();
    expect(screen.getByText('Skip 24 cards')).toBeDefined();
  });

  it('keeps unpriced cards visible when there are no matching cards', async () => {
    // arrange
    sift = await createFakeClient().getSift('fake-sift-1');

    // act
    renderList();

    // assert
    expect(screen.getByText('No cards meet the threshold')).toBeDefined();
    expect(
      screen.getByText('Check the unpriced cards manually.'),
    ).toBeDefined();
    expect(
      screen.getByRole('listitem', { name: 'Card 3: Reflect' }),
    ).toBeDefined();
    expect(screen.getByText('Skip 2 cards')).toBeDefined();
  });

  it('shows a single full stack skip when all cards have prices below the threshold', async () => {
    // arrange
    sift = await createFakeClient().getSift('fake-sift-1');
    sift.rows[2].purchase_price = '0.15';

    // act
    renderList();

    // assert
    expect(screen.getByText('No cards meet the threshold')).toBeDefined();
    expect(
      screen.getByText('All cards in this stack are below the minimum price.'),
    ).toBeDefined();
    expect(screen.getByText('Skip 3 cards')).toBeDefined();
    expect(screen.queryByText('Review')).toBeNull();
  });

  it('uses the existing placeholder for a card without a thumbnail URL', () => {
    // arrange
    sift.rows[1].image_urls.small = null;

    // act
    renderList();

    const opt = screen.getByRole('listitem', { name: 'Card 2: Glimpse' });
    // assert
    expect(opt.querySelector('img')!.getAttribute('src')).toMatch(
      /^data:image\/svg\+xml/,
    );
  });
});
