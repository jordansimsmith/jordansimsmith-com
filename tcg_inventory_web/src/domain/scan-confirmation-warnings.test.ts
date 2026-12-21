import { describe, expect, it } from 'vitest';
import type { CatalogCard, Game } from '../api/client';
import { getGame } from './games';
import { findScanConfirmationWarnings } from './scan-confirmation-warnings';

const baseGame: Game = {
  id: 'mtg',
  display_name: 'Test game',
  language: 'en',
  scanning_enabled: true,
  csv_import_enabled: true,
  sifting_enabled: true,
  default_finish_id: 'normal',
  finishes: [],
  scan_review_image_regions: [],
  scan_confirmation_name_keywords: [],
  scan_confirmation_set_keywords: [],
};
const TEST_GAMES: Game[] = [
  baseGame,
  {
    ...baseGame,
    id: 'pokemon',
    scan_confirmation_name_keywords: [
      'cosmos holo',
      'cosmo holo',
      'stamp',
      'staff',
      'pokemon center',
      'energy holo',
      'mirror reverse holo',
      'poke ball',
      'master ball',
      'quick ball',
      'love ball',
      'dusk ball',
      'friend ball',
      'promo',
      'prize pack',
    ],
    scan_confirmation_set_keywords: [
      'deck exclusives',
      'trainer kit',
      'starter set',
      'my first battle',
      'trading card game classic',
      'trick or trade',
      'prize pack',
      'battle academy',
      'world championship decks',
      'promo',
    ],
  },
  {
    ...baseGame,
    id: 'pokemon_jp',
    scan_confirmation_name_keywords: [
      'master ball',
      'poke ball',
      'quick ball',
      'mirror foil',
      'stamp',
      'peelable ditto',
      'promo',
    ],
    scan_confirmation_set_keywords: [
      'battle academy',
      'deck',
      'starter',
      'trainer box',
      'tcg classic',
      'promo',
    ],
  },
  { ...baseGame, id: 'pokemon_cn' },
];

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
    ['pokemon', 'Eevee', 'SM Trainer Kit Alolan Ninetales', 'trainer kit'],
    ['pokemon', 'Chespin', 'Kalos Starter Set', 'starter set'],
    ['pokemon', 'Pikachu', 'My First Battle', 'my first battle'],
    [
      'pokemon',
      'Bulbasaur',
      'Trading Card Game Classic',
      'trading card game classic',
    ],
    [
      'pokemon',
      'VS Seeker (Energy Holo)',
      'EX FireRed & LeafGreen',
      'energy holo',
    ],
    [
      'pokemon',
      'Grass Energy (Mirror Reverse Holo)',
      '2020 Energies',
      'mirror reverse holo',
    ],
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
    ['pokemon', 'Accelgor (Poke Ball Pattern)', 'White Flare', 'poke ball'],
    ['pokemon', "Erika's Oddish (Poké Ball)", 'Ascended Heroes', 'poke ball'],
    ['pokemon', 'Abra (Master Ball)', '151', 'master ball'],
    ['pokemon', 'Grubbin (Quick Ball)', 'Ascended Heroes', 'quick ball'],
    ['pokemon', 'Wurmple (Love Ball)', 'Ascended Heroes', 'love ball'],
    ['pokemon', 'Sneasel (Dusk Ball)', 'Ascended Heroes', 'dusk ball'],
    ['pokemon', 'Chikorita (Friend Ball)', 'Ascended Heroes', 'friend ball'],
    ['pokemon_jp', 'Abra (Master Ball Pattern)', '151', 'master ball'],
    ['pokemon_jp', 'Abra (Poké Ball Pattern)', '151', 'poke ball'],
    ['pokemon_jp', 'Abra (Poké Ball)', '151', 'poke ball'],
    ['pokemon_jp', 'Bisharp (Quick Ball)', 'Promos', 'quick ball'],
    ['pokemon_jp', 'Bisharp (Quick Ball Pattern)', 'Promos', 'quick ball'],
    ['pokemon_jp', 'Abra (Mirror Foil)', 'Set', 'mirror foil'],
    ['pokemon_jp', 'Basic Fire Energy (Cinderace Stamped)', 'Set', 'stamp'],
    ['pokemon_jp', 'Bidoof (Peelable Ditto)', 'Pokémon GO', 'peelable ditto'],
    ['pokemon_jp', 'Pikachu', 'Battle Academy', 'battle academy'],
    ['pokemon_jp', 'Pikachu', 'SI: Start Deck 100', 'deck'],
    [
      'pokemon_jp',
      'Pikachu',
      'SV: ex Starter Set Fuecoco & Ampharos ex',
      'starter',
    ],
    ['pokemon_jp', 'Pikachu', 'SV: Premium Trainer Box ex', 'trainer box'],
    ['pokemon_jp', 'Bulbasaur', 'Pokemon TCG Classic: Venusaur', 'tcg classic'],
  ])('flags %s printing %s', async (gameId, name, setName, warning) => {
    // arrange
    const games = TEST_GAMES;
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

  it.each([
    ['pokemon', 'Flareon (Promo)', 'SM Black Star Promos'],
    ['pokemon', 'Flareon (Promo)', 'Jungle'],
    ['pokemon', 'Flareon', 'SM Black Star Promos'],
    ['pokemon_jp', 'Pikachu (Promo)', 'Expansion Pack'],
    ['pokemon_jp', 'Pikachu', 'SV-P Promotional Cards'],
  ])(
    'warns once for a Normal %s promo %s in %s',
    async (gameId, name, setName) => {
      // arrange
      const games = TEST_GAMES;
      const card: CatalogCard = {
        game: gameId,
        external_id: 'promo-printing',
        name,
        set_code: null,
        set_name: setName,
        collector_number: '1',
        image_urls: { small: null, normal: null },
        available_finishes: ['normal'],
      };

      // act / assert
      expect(
        findScanConfirmationWarnings(getGame(games, gameId), card),
      ).toEqual(['promo']);
    },
  );

  it('shows one reason when the name and set match the same keyword', async () => {
    // arrange
    const games = TEST_GAMES;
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
    ['pokemon', 'Poké Ball'],
    ['pokemon', 'Quick Ball'],
    ['pokemon', 'Friend Ball'],
    ['pokemon', 'Love Ball'],
    ['pokemon', 'Dusk Ball'],
    ['pokemon_jp', 'Poké Ball'],
    ['pokemon_jp', 'Master Ball'],
    ['pokemon_jp', 'Quick Ball'],
    ['pokemon_jp', 'Friend Ball'],
    ['pokemon_jp', 'Love Ball'],
    ['pokemon_jp', 'Dusk Ball'],
    ['pokemon_jp', 'Deck Exchange'],
    ['pokemon_jp', 'Silver Mirror'],
    ['mtg', 'Card (Cosmos Holo)'],
    ['mtg', 'Card (Promo)'],
    ['pokemon_cn', 'Pikachu (Master Ball Pattern)'],
    ['pokemon_cn', 'Pikachu (Promo)'],
  ])(
    'does not flag ordinary or out-of-scope %s card %s',
    async (gameId, name) => {
      // arrange
      const games = TEST_GAMES;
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

  it('does not flag the ordinary Ultra Prism Eevee', async () => {
    // arrange
    const games = TEST_GAMES;
    const card: CatalogCard = {
      game: 'pokemon',
      external_id: '157721',
      name: 'Eevee',
      set_code: 'UPR',
      set_name: 'Ultra Prism',
      collector_number: '104/156',
      image_urls: { small: null, normal: null },
      available_finishes: ['normal'],
    };

    // act / assert
    expect(
      findScanConfirmationWarnings(getGame(games, 'pokemon'), card),
    ).toEqual([]);
  });
});
