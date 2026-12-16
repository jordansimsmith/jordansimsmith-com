import { describe, expect, it } from 'vitest';
import type { CatalogCard } from '../api/client';
import { createFakeClient } from '../api/fake-client';
import { getGame } from './games';
import { findScanConfirmationWarnings } from './scan-confirmation-warnings';

describe('findScanConfirmationWarnings', () => {
  it.each([
    ['pokemon', 'Abra - 063/165 (Cosmos Holo)', '151', 'cosmos holo'],
    ['pokemon', 'Pikachu (Cosmo Holo)', 'Promos', 'cosmo holo'],
    ['pokemon', 'Absol (Expansion Stamp Holo)', 'Promos', 'stamp'],
    ['pokemon', 'Ampharos - 075 [STAFF]', 'Promos', 'staff'],
    [
      'pokemon',
      'Magneton - 159 (Pokémon Center Exclusive)',
      'Promos',
      'pokemon center',
    ],
    ['pokemon', 'Alakazam', 'Deck Exclusives', 'deck exclusives'],
    [
      'pokemon',
      'Mimikyu',
      'Trick or Trade BOOster Bundle 2024',
      'trick or trade',
    ],
    ['pokemon', 'Charizard V', 'Prize Pack Series Cards', 'prize pack'],
    [
      'pokemon',
      'Houndoom - Armarouge 23',
      'Battle Academy 2024',
      'battle academy',
    ],
    [
      'pokemon',
      'AZ - 2015 (Rowan Stavenow)',
      'World Championship Decks',
      'world championship decks',
    ],
    [
      'pokemon',
      'Accelgor (Poke Ball Pattern)',
      'White Flare',
      'poke ball pattern',
    ],
    ['pokemon_jp', 'Abra (Master Ball Pattern)', '151', 'master ball pattern'],
    ['pokemon_jp', 'Abra (Poké Ball Pattern)', '151', 'poke ball pattern'],
    [
      'pokemon_jp',
      'Bisharp (Quick Ball Pattern)',
      'Promos',
      'quick ball pattern',
    ],
    ['pokemon_jp', 'Abra (Mirror Foil)', 'Set', 'mirror foil'],
    ['pokemon_jp', 'Basic Fire Energy (Cinderace Stamped)', 'Set', 'stamp'],
    ['pokemon_jp', 'Bidoof (Peelable Ditto)', 'Pokémon GO', 'peelable ditto'],
    ['pokemon_jp', 'Pikachu', 'Battle Academy', 'battle academy'],
  ])('flags %s printing %s', async (gameId, name, setName, warning) => {
    // arrange
    const { games } = await createFakeClient().getGames();
    const card: CatalogCard = {
      game: gameId,
      external_id: 'printing',
      name,
      set_code: null,
      set_name: setName,
      collector_number: '1',
      image_urls: { small: null, normal: null },
      available_finishes: ['holofoil'],
    };

    // act / assert
    expect(
      findScanConfirmationWarnings(getGame(games, gameId), card),
    ).toContain(warning);
  });

  it('shows one reason when the name and set match the same keyword', async () => {
    // arrange
    const { games } = await createFakeClient().getGames();
    const card: CatalogCard = {
      game: 'pokemon',
      external_id: 'printing',
      name: 'Charizard V (Prize Pack Series 1)',
      set_code: null,
      set_name: 'Prize Pack Series Cards',
      collector_number: '1',
      image_urls: { small: null, normal: null },
      available_finishes: ['holofoil'],
    };

    // act / assert
    expect(
      findScanConfirmationWarnings(getGame(games, 'pokemon'), card),
    ).toEqual(['prize pack']);
  });

  it.each([
    ['pokemon', 'Cosmog'],
    ['pokemon', 'Reset Stamp'],
    ['pokemon', 'Unfair Stamp'],
    ['pokemon', 'League Staff'],
    ['pokemon', 'Pokémon Center Lady'],
    ['pokemon', 'Master Ball'],
    ['pokemon_jp', 'Quick Ball'],
    ['pokemon_jp', 'Deck Exchange'],
    ['pokemon_jp', 'Silver Mirror'],
    ['mtg', 'Card (Cosmos Holo)'],
    ['pokemon_cn', 'Pikachu (Master Ball Pattern)'],
  ])(
    'does not flag ordinary or out-of-scope %s card %s',
    async (gameId, name) => {
      // arrange
      const { games } = await createFakeClient().getGames();
      const card: CatalogCard = {
        game: gameId,
        external_id: 'printing',
        name,
        set_code: null,
        set_name: 'Normal set',
        collector_number: '1',
        image_urls: { small: null, normal: null },
        available_finishes: ['normal'],
      };

      // act / assert
      expect(
        findScanConfirmationWarnings(getGame(games, gameId), card),
      ).toEqual([]);
    },
  );
});
