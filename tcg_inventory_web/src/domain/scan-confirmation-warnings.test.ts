import { describe, expect, it } from 'vitest';
import type { CatalogCard, Game } from '../api/client';
import { findScanConfirmationWarnings } from './scan-confirmation-warnings';

const game: Game = {
  id: 'test-game',
  display_name: 'Test game',
  language: 'en',
  scanning_enabled: true,
  csv_import_enabled: true,
  sifting_enabled: true,
  default_sift_price_threshold: '0.30',
  default_finish_id: 'normal',
  finishes: [],
  scan_review_image_regions: [],
  scan_confirmation_name_keywords: ['special finish', 'event'],
  scan_confirmation_set_keywords: ['limited set', 'event'],
};

const card: CatalogCard = {
  game: game.id,
  external_id: 'test-card',
  name: 'Ordinary Card',
  set_code: null,
  set_name: 'Ordinary Set',
  collector_number: '1',
  image_urls: { small: null, normal: null },
  available_finishes: ['normal'],
};

describe('findScanConfirmationWarnings', () => {
  it.each([
    'Card (Special Finish)',
    'Card [Special Finish]',
    'Card - Special Finish',
  ])('matches name qualifiers in %s', (name) => {
    // arrange
    const printing = { ...card, name };

    // act / assert
    expect(findScanConfirmationWarnings(game, printing)).toEqual([
      'special finish',
    ]);
  });

  it.each([
    'Special Finish',
    'Special Finish Collector',
    'Special Finish (Ordinary Printing)',
  ])('does not match keywords in the base card name %s', (name) => {
    // arrange
    const printing = { ...card, name };

    // act / assert
    expect(findScanConfirmationWarnings(game, printing)).toEqual([]);
  });

  it('matches keywords anywhere in the set name', () => {
    // arrange
    const printing = { ...card, set_name: 'Annual Limited Set Collection' };

    // act / assert
    expect(findScanConfirmationWarnings(game, printing)).toEqual([
      'limited set',
    ]);
  });

  it('ignores case and accents in card metadata and configured keywords', () => {
    // arrange
    const configuredGame = {
      ...game,
      scan_confirmation_name_keywords: ['Spécial Finish'],
      scan_confirmation_set_keywords: ['LIMITED SÉT'],
    };
    const printing = {
      ...card,
      name: 'Card (SPECIAL FÍNISH)',
      set_name: 'Limited Set Collection',
    };

    // act / assert
    expect(findScanConfirmationWarnings(configuredGame, printing)).toEqual([
      'Spécial Finish',
      'LIMITED SÉT',
    ]);
  });

  it('combines matching name and set keywords', () => {
    // arrange
    const printing = {
      ...card,
      name: 'Card (Special Finish)',
      set_name: 'Limited Set',
    };

    // act / assert
    expect(findScanConfirmationWarnings(game, printing)).toEqual([
      'special finish',
      'limited set',
    ]);
  });

  it('returns one warning when the name and set match the same keyword', () => {
    // arrange
    const printing = {
      ...card,
      name: 'Card (Event)',
      set_name: 'Event Collection',
    };

    // act / assert
    expect(findScanConfirmationWarnings(game, printing)).toEqual(['event']);
  });

  it('does not warn when no configured keywords match', () => {
    // act / assert
    expect(findScanConfirmationWarnings(game, card)).toEqual([]);
  });

  it('does not warn when the game configures no keywords', () => {
    // arrange
    const configuredGame = {
      ...game,
      scan_confirmation_name_keywords: [],
      scan_confirmation_set_keywords: [],
    };
    const printing = {
      ...card,
      name: 'Card (Special Finish)',
      set_name: 'Limited Set',
    };

    // act / assert
    expect(findScanConfirmationWarnings(configuredGame, printing)).toEqual([]);
  });
});
