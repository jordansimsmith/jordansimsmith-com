import type {
  ApiClient,
  BuyerAddress,
  CatalogCard,
  FindCardAlternativesResponse,
  Condition,
  ConfirmScanRequest,
  CreateImportResponse,
  CreateSiftResponse,
  CreateScanRequest,
  CreateScanResponse,
  Finish,
  Game,
  GameId,
  FindCardAlternativesRequest,
  SearchCardsRequest,
  SearchCardsResponse,
  FindPhotosResponse,
  FindScansParams,
  FindScansResponse,
  FindImportsResponse,
  FindSiftsParams,
  FindSiftsResponse,
  FindOrdersResponse,
  FindSkusParams,
  FindSkusResponse,
  FindUnitsResponse,
  GenerationStatus,
  GetCardRequest,
  GetCardResponse,
  GetFetchTcgAccountResponse,
  ImageUrls,
  ImportDetail,
  ImportRow,
  ImportStatus,
  ImportSummary,
  SiftDetail,
  SiftRow,
  SiftSummary,
  OrderDetail,
  OrderLine,
  OrderNeighborCard,
  OrderState,
  OrderSummary,
  OrderUnit,
  PlacementInstruction,
  PricingResponse,
  PublishResponse,
  RepricingResponse,
  RepricingStatus,
  Report,
  ReportResponse,
  RowDecision,
  ScanDetail,
  ScanConfirmationRow,
  ScanFile,
  ScanRow,
  ScanRowUpload,
  ScanRowStatus,
  ScanStatus,
  ScanSummary,
  OrderSettingsResponse,
  GetSkuResponse,
  Sku,
  SkuUnit,
  UnitStatus,
  UpdateOrderSettingsRequest,
  UpdateFetchTcgCredentialsRequest,
  UpdateFetchTcgCredentialsResponse,
  UpdatePricingRequest,
  UpdateUnitResponse,
} from './client';
import { getGame } from '../domain/games';
import {
  MAX_SCAN_FILE_BYTES,
  compareScanFilenames,
} from '../domain/scan-files';

const VALID_CONDITIONS: Condition[] = ['NM', 'LP', 'MP', 'HP', 'DMG'];
const SKU_PAGE_SIZE = 20;
const MAGIC_THE_GATHERING = { id: 'mtg' };
const POKEMON_ENGLISH = { id: 'pokemon' };
const POKEMON_JAPANESE = { id: 'pokemon_jp' };
const POKEMON_CHINESE = { id: 'pokemon_cn' };
const FAKE_GAMES: Game[] = [
  {
    id: 'mtg',
    display_name: 'Magic: The Gathering',
    language: 'en',
    scanning_enabled: true,
    csv_import_enabled: true,
    sifting_enabled: true,
    default_finish_id: 'normal',
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'foil', display_name: 'Foil' },
      { id: 'etched', display_name: 'Etched' },
    ],
    scan_confirmation_name_keywords: [],
    scan_confirmation_set_keywords: [],
    scan_review_image_regions: [
      {
        id: 'set_code',
        display_name: 'Set code',
        x: 0,
        y: 0.9,
        width: 0.25,
        height: 0.1,
      },
      {
        id: 'set_symbol',
        display_name: 'Set symbol',
        x: 0.75,
        y: 0.535,
        width: 0.25,
        height: 0.1,
      },
    ],
  },
  {
    id: 'pokemon',
    display_name: 'Pokémon (EN)',
    language: 'en',
    scanning_enabled: true,
    csv_import_enabled: false,
    sifting_enabled: false,
    default_finish_id: 'normal',
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'holofoil', display_name: 'Holofoil' },
      { id: 'reverse_holofoil', display_name: 'Reverse Holofoil' },
    ],
    scan_confirmation_name_keywords: [
      'cosmos holo',
      'cosmos reverse holo',
      'cosmo holo',
      'cosmos foil',
      'cosmo foil',
      'cracked ice',
      'sequin',
      'confetti',
      'water web',
      'tinsel',
      'vertical stripe',
      'line holo',
      'pixel holo',
      'sheen holo',
      'sparkle holo',
      'starless holo',
      'energy holo',
      'mirror reverse holo',
      'poke ball',
      'master ball',
      'friend ball',
      'love ball',
      'dusk ball',
      'quick ball',
      'energy symbol pattern',
      'promo',
      'stamp',
      'staff',
      'prerelease',
      'exclusive',
      'pokemon center',
      'league',
      'championship',
      'prize pack',
      'player rewards',
      'trick or trade',
      'yellow a alternate',
      '1st edition',
      'shadowless',
      'no e-reader code',
      'deck',
    ],
    scan_confirmation_set_keywords: [
      'deck exclusives',
      'trainer kit',
      'starter set',
      'my first battle',
      'trading card game classic',
      'promo',
      'battle academy',
      'world championship decks',
      'prize pack',
      'trick or trade',
    ],
    scan_review_image_regions: [
      {
        id: 'set_and_number',
        display_name: 'Set and number',
        x: 0,
        y: 0.88,
        width: 0.5,
        height: 0.12,
      },
      {
        id: 'artwork_stamps_left',
        display_name: 'Left artwork stamps',
        x: 0,
        y: 0.32,
        width: 0.45,
        height: 0.22,
      },
      {
        id: 'artwork_stamps_right',
        display_name: 'Right artwork stamps',
        x: 0.55,
        y: 0.32,
        width: 0.45,
        height: 0.22,
      },
    ],
  },
  {
    id: 'pokemon_jp',
    display_name: 'Pokémon (JP)',
    language: 'ja',
    scanning_enabled: true,
    csv_import_enabled: false,
    sifting_enabled: false,
    default_finish_id: 'normal',
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'holofoil', display_name: 'Holofoil' },
    ],
    scan_confirmation_name_keywords: [
      'poke ball',
      'master ball',
      'friend ball',
      'love ball',
      'dusk ball',
      'quick ball',
      'energy symbol pattern',
      'team rocket pattern',
      'terastal pattern',
      'promo',
      'stamp',
      'mirror holo',
      'mirror foil',
      'reverse holofoil',
      'peelable ditto',
      'no rarity symbol',
    ],
    scan_confirmation_set_keywords: [
      'promo',
      'battle academy',
      'world championships yokohama deck',
      'deck',
      'starter',
      'trainer box',
      'tcg classic',
    ],
    scan_review_image_regions: [
      {
        id: 'set_and_number',
        display_name: 'Set and number',
        x: 0,
        y: 0.85,
        width: 0.5,
        height: 0.15,
      },
      {
        id: 'artwork_stamps_left',
        display_name: 'Left artwork stamps',
        x: 0,
        y: 0.3,
        width: 0.48,
        height: 0.28,
      },
      {
        id: 'artwork_stamps_right',
        display_name: 'Right artwork stamps',
        x: 0.52,
        y: 0.3,
        width: 0.48,
        height: 0.28,
      },
      {
        id: 'lower_right_stamp_and_foil',
        display_name: 'Lower-right stamp and foil',
        x: 0.42,
        y: 0.54,
        width: 0.58,
        height: 0.35,
      },
    ],
  },
  {
    id: 'pokemon_cn',
    display_name: 'Pokémon (CN)',
    language: 'zh-Hans',
    scanning_enabled: true,
    csv_import_enabled: false,
    sifting_enabled: false,
    default_finish_id: 'normal',
    finishes: [
      { id: 'normal', display_name: 'Normal' },
      { id: 'holofoil', display_name: 'Holofoil' },
    ],
    scan_confirmation_name_keywords: [],
    scan_confirmation_set_keywords: [],
    scan_review_image_regions: [
      {
        id: 'set_and_number',
        display_name: 'Set and number',
        x: 0,
        y: 0.85,
        width: 0.5,
        height: 0.15,
      },
      {
        id: 'artwork_stamps_left',
        display_name: 'Left artwork stamps',
        x: 0,
        y: 0.3,
        width: 0.48,
        height: 0.28,
      },
      {
        id: 'artwork_stamps_right',
        display_name: 'Right artwork stamps',
        x: 0.52,
        y: 0.3,
        width: 0.48,
        height: 0.28,
      },
      {
        id: 'lower_right_stamp_and_foil',
        display_name: 'Lower-right stamp and foil',
        x: 0.42,
        y: 0.54,
        width: 0.58,
        height: 0.35,
      },
    ],
  },
];
const FAKE_CATALOG_CARDS = [
  {
    game: 'mtg',
    external_id: 'f29ba16f-c8fb-42fe-aabf-87089cb214a7',
    name: 'Lightning Bolt',
    set_code: 'm11',
    set_name: 'Magic 2011',
    collector_number: '146',
    image_urls: fakeImageUrls(
      'f29ba16f-c8fb-42fe-aabf-87089cb214a7',
      'Lightning Bolt',
      'M11',
    ),
    available_finishes: ['normal', 'foil'],
  },
  {
    game: 'mtg',
    external_id: 'f29ba16f-c8fb-42fe-aabf-87089cb214a8',
    name: 'Lightning Bolt',
    set_code: '2xm',
    set_name: 'Double Masters',
    collector_number: '132',
    image_urls: fakeImageUrls(
      'f29ba16f-c8fb-42fe-aabf-87089cb214a8',
      'Lightning Bolt',
      '2XM',
    ),
    available_finishes: ['normal', 'foil', 'etched'],
  },
  {
    game: 'mtg',
    external_id: 'f29ba16f-c8fb-42fe-aabf-87089cb214a9',
    name: 'Lightning Bolt',
    set_code: 'sta',
    set_name: 'Strixhaven Mystical Archive',
    collector_number: '42',
    image_urls: fakeImageUrls(
      'f29ba16f-c8fb-42fe-aabf-87089cb214a9',
      'Lightning Bolt',
      'STA',
    ),
    available_finishes: ['normal', 'foil'],
  },
  {
    game: 'mtg',
    external_id: '6a0b230b-d391-4998-a3f7-7b158a0ec2cd',
    name: 'Llanowar Elves',
    set_code: 'm19',
    set_name: 'Core Set 2019',
    collector_number: '314',
    image_urls: fakeImageUrls('fake-llanowar-elves', 'Llanowar Elves', 'DOM'),
    available_finishes: ['normal', 'foil'],
  },
  {
    game: 'mtg',
    external_id: '323db259-d35e-467d-9a46-4adcb2fc107c',
    name: 'Opt',
    set_code: 'xln',
    set_name: 'Ixalan',
    collector_number: '65',
    image_urls: fakeImageUrls('fake-opt', 'Opt', 'DOM'),
    available_finishes: ['normal', 'foil'],
  },
  {
    game: 'mtg',
    external_id: '4f616706-ec97-4923-bb1e-11a69fbaa1f8',
    name: 'Counterspell',
    set_code: 'mh2',
    set_name: 'Modern Horizons 2',
    collector_number: '267',
    image_urls: fakeImageUrls('fake-counterspell', 'Counterspell', 'MH2'),
    available_finishes: ['normal', 'foil', 'etched'],
  },
  {
    game: 'pokemon',
    external_id: '226395',
    name: 'Charizard',
    set_code: 'SWSH04',
    set_name: 'Vivid Voltage',
    collector_number: '025/185',
    image_urls: fakeImageUrls('226395', 'Charizard', 'SWSH04'),
    available_finishes: ['normal', 'reverse_holofoil'],
  },
  {
    game: 'pokemon',
    external_id: '124026',
    name: 'Charizard',
    set_code: 'EVO',
    set_name: 'Evolutions',
    collector_number: '11/108',
    image_urls: fakeImageUrls('124026', 'Charizard', 'EVO'),
    available_finishes: ['holofoil'],
  },
  {
    game: 'pokemon_jp',
    external_id: '566488',
    name: 'Snorlax',
    set_code: 'SV2a',
    set_name: 'Pokémon Card 151',
    collector_number: '143/165',
    image_urls: fakeImageUrls('566488', 'Snorlax', 'SV2a'),
    available_finishes: ['normal'],
  },
  {
    game: 'pokemon_jp',
    external_id: '566685',
    name: 'Snorlax (Poké Ball Pattern)',
    set_code: 'SV2a',
    set_name: 'Pokémon Card 151',
    collector_number: '143/165',
    image_urls: fakeImageUrls('566685', 'Snorlax (Poké Ball Pattern)', 'SV2a'),
    available_finishes: ['holofoil'],
  },
  {
    game: 'pokemon_jp',
    external_id: '566838',
    name: 'Snorlax (Master Ball Pattern)',
    set_code: 'SV2a',
    set_name: 'Pokémon Card 151',
    collector_number: '143/165',
    image_urls: fakeImageUrls(
      '566838',
      'Snorlax (Master Ball Pattern)',
      'SV2a',
    ),
    available_finishes: ['holofoil'],
  },
  {
    game: 'pokemon_cn',
    external_id: 'pkcn_151c-001:151_C_standard_normal',
    name: 'Bulbasaur',
    set_code: null,
    set_name: 'Pokémon 151',
    collector_number: '001/151',
    image_urls: fakeImageUrls(
      'pkcn_151c-001:151_C_standard_normal',
      'Bulbasaur',
    ),
    available_finishes: ['normal'],
  },
  {
    game: 'pokemon_cn',
    external_id: 'pkcn_151c-001:151_C_MBP_foil',
    name: 'Bulbasaur',
    set_code: null,
    set_name: 'Pokémon 151',
    collector_number: '001/151',
    image_urls: fakeImageUrls('pkcn_151c-001:151_C_MBP_foil', 'Bulbasaur'),
    available_finishes: ['holofoil'],
  },
] satisfies CatalogCard[];
const FAKE_CATALOG_PAGE_SIZE = 2;

function copyCatalogCard(card: CatalogCard): CatalogCard {
  return {
    ...card,
    image_urls: { ...card.image_urls },
    available_finishes: [...card.available_finishes],
  };
}

function catalogPage(
  cards: CatalogCard[],
  offset: number,
  limit = FAKE_CATALOG_PAGE_SIZE,
): FindCardAlternativesResponse {
  const page = cards.slice(offset, offset + limit);
  const nextOffset = offset + page.length;
  return {
    cards: page.map(copyCatalogCard),
    next_continuation: nextOffset < cards.length ? `fake:${nextOffset}` : null,
  };
}

function catalogOffset(continuation?: string): number {
  if (!continuation) {
    return 0;
  }
  const match = /^fake:(\d+)$/.exec(continuation);
  if (!match) {
    throw new Error('invalid continuation');
  }
  return Number(match[1]);
}
type SeedSku = [
  externalId: string,
  name: string,
  setCode: string,
  setName: string,
  collectorNumber: string,
  finish: Finish,
  condition: Condition,
  inStockCount: number,
  reservedCount: number,
  soldCount?: number,
];

// prettier-ignore
const seedSkus: SeedSku[] = [
  ['bd3d4b4b-cf31-4f89-8140-9650edb03c7b', 'Ancient Tomb', 'uma', 'Ultimate Masters', '236', 'normal', 'LP', 1, 0],
  ['01b186af-8825-4257-80fd-9c1ecdb21414', 'Arcane Signet', 'c21', 'Commander 2021', '234', 'normal', 'NM', 5, 1],
  ['307d4236-1e54-43e3-83f1-063d49d16dda', 'Birds of Paradise', 'm12', 'Magic 2012', '165', 'normal', 'MP', 2, 0],
  ['18adbda4-8d36-47cd-afbc-c785aaa8ed80', 'Blightsteel Colossus', '2xm', 'Double Masters', '235', 'normal', 'NM', 1, 0],
  ['3e4e6787-af32-44f2-ac56-6f348254aa6d', 'Brainstorm', 'ema', 'Eternal Masters', '40', 'normal', 'NM', 4, 0],
  ['1920dae4-fb92-4f19-ae4b-eb3276b8dac7', 'Counterspell', 'mh2', 'Modern Horizons 2', '267', 'normal', 'NM', 3, 0],
  ['1920dae4-fb92-4f19-ae4b-eb3276b8dac7', 'Counterspell', 'mh2', 'Modern Horizons 2', '267', 'foil', 'NM', 1, 0],
  ['4a433310-3fe2-4156-864d-7a6b2638340b', 'Cultivate', 'm21', 'Core Set 2021', '177', 'normal', 'NM', 6, 0],
  ['205c4689-8b02-4d40-9274-3c1fcafa8b82', 'Cyclonic Rift', 'rtr', 'Return to Ravnica', '35', 'normal', 'LP', 2, 1],
  ['95f27eeb-6f14-4db3-adb9-9be5ed76b34b', 'Dark Ritual', 'a25', 'Masters 25', '82', 'normal', 'NM', 3, 0],
  ['a24b4cb6-cebb-428b-8654-74347a6a8d63', 'Demonic Tutor', 'cmm', 'Commander Masters', '150', 'normal', 'MP', 1, 0],
  ['571bc9eb-8d13-4008-86b5-2e348a326d58', 'Dockside Extortionist', 'c19', 'Commander 2019', '24', 'normal', 'LP', 1, 1],
  ['29ba5a2d-d787-4214-8cd7-7f2bcea938f8', 'Doubling Season', 'bbd', 'Battlebond', '195', 'normal', 'NM', 1, 0],
  ['f0a51425-d796-48b8-b68c-bc21fb465c81', 'Elvish Aberration', 'a25', 'Masters 25', '167', 'normal', 'NM', 2, 1],
  ['deb5ca6a-f91d-443d-ad84-6fe1e80bfb51', 'Elvish Mystic', 'm15', 'Magic 2015', '173', 'normal', 'NM', 6, 0],
  ['39704000-65d3-4d39-849e-a3b617376bbc', 'Eternal Witness', 'cmm', 'Commander Masters', '286', 'normal', 'NM', 3, 0],
  ['b841bfa8-7c17-4df2-8466-780ab9a4a53a', 'Fabled Passage', 'eld', 'Throne of Eldraine', '244', 'normal', 'NM', 2, 0],
  ['c1aac0f5-1d01-4673-b8d3-878d9a1d423c', 'Farseek', 'msc', 'Marvel Super Heroes Commander', '173', 'normal', 'LP', 4, 0],
  ['3ef87948-0ad9-4757-a692-2262c8e24367', 'Fellwar Stone', 'mbc', 'Mystery Booster Commander Edition', '74', 'normal', 'MP', 3, 0],
  ['e9be371c-c688-44ad-ab71-bd4c9f242d58', 'Force of Negation', 'mh1', 'Modern Horizons', '52', 'foil', 'NM', 1, 0],
  ['82d7de2b-c909-48dc-9ab7-c4a8328e37bb', 'Ghostly Prison', 'chk', 'Champions of Kamigawa', '10', 'normal', 'HP', 0, 0],
  ['b2e2a777-0705-4a37-937d-c6e020ebc0f0', 'Goblin Guide', 'zen', 'Zendikar', '126', 'normal', 'DMG', 1, 0],
  ['0bc3401f-935b-45ce-b1e6-300a5d9dfd4f', 'Hellkite Tyrant', 'gtc', 'Gatecrash', '94', 'normal', 'NM', 1, 0, 1],
  ['48caf4c4-745c-4072-bf3d-1a3fa7c3bc9c', 'Jeska, Thrice Reborn', 'cmr', 'Commander Legends', '186', 'etched', 'NM', 1, 0],
  ['85d207ac-0680-47ef-85d9-4323c1321d6f', "Kodama's Reach", 'chk', 'Champions of Kamigawa', '225', 'normal', 'MP', 5, 0],
  ['4eaac4fd-95f5-4f38-b593-0101e79a20f9', 'Lightning Bolt', 'sta', 'Strixhaven Mystical Archive', '42', 'normal', 'NM', 4, 0],
  ['4eaac4fd-95f5-4f38-b593-0101e79a20f9', 'Lightning Bolt', 'sta', 'Strixhaven Mystical Archive', '42', 'normal', 'LP', 2, 0],
  ['b61634ae-05be-4b56-8ebb-9d4ade902e42', 'Lightning Greaves', 'msc', 'Marvel Super Heroes Commander', '202', 'normal', 'NM', 3, 1],
  ['581b7327-3215-4a4f-b4ae-d9d4002ba882', 'Llanowar Elves', 'dom', 'Dominaria', '168', 'normal', 'NM', 6, 0],
  ['4d960186-4559-4af0-bd22-63baa15f8939', 'Mana Crypt', '2xm', 'Double Masters', '270', 'normal', 'NM', 0, 1],
  ['40140991-cffa-4b52-9a25-37e9a8aa9ddd', 'Mystic Remora', 'dmr', 'Dominaria Remastered', '59', 'normal', 'LP', 2, 0],
  ['25f2e4d0-effd-4e83-b7aa-1a0d8f120951', 'Opt', 'dom', 'Dominaria', '60', 'normal', 'NM', 5, 0],
  ['061df0a2-1967-4ddd-84e3-3ecf3af98f6b', 'Path to Exile', 'mm3', 'Modern Masters 2017', '17', 'normal', 'NM', 3, 0],
  ['81c908ee-e70a-4406-a32d-ab5ab17e67b1', 'Ponder', 'm12', 'Magic 2012', '73', 'normal', 'HP', 1, 0],
  ['d6914dba-0d27-4055-ac34-b3ebf5802221', 'Rhystic Study', 'jmp', 'Jumpstart', '169', 'normal', 'NM', 2, 1],
  ['91c7707a-bae0-4196-bf26-d276f57b7369', 'Sakura-Tribe Elder', 'chk', 'Champions of Kamigawa', '239', 'normal', 'NM', 4, 0],
  ['58b26011-e103-45c4-a253-900f4e6b2eeb', 'Sol Ring', 'cmr', 'Commander Legends', '472', 'normal', 'NM', 6, 2],
  ['58b26011-e103-45c4-a253-900f4e6b2eeb', 'Sol Ring', 'cmr', 'Commander Legends', '472', 'normal', 'MP', 2, 0],
  ['b5c45f3d-cf12-4db7-b161-9539ed969ca7', 'Swiftfoot Boots', 'cmr', 'Commander Legends', '474', 'normal', 'NM', 3, 0],
  ['cc9ece2f-7eda-4fc5-a562-3e16e71560e9', 'Swords to Plowshares', 'sta', 'Strixhaven Mystical Archive', '10', 'normal', 'NM', 2, 0],
  ['d5b5d2a7-8185-4df0-a35a-f89c12857f87', 'Sylvan Library', 'ema', 'Eternal Masters', '187', 'normal', 'LP', 1, 0],
];

const seedPokemonSkus: SeedSku[] = [
  [
    '283917',
    'Abomasnow',
    'lost-origin',
    'Lost Origin',
    '043/196',
    'normal',
    'NM',
    1,
    1,
  ],
  [
    '283917',
    'Abomasnow',
    'lost-origin',
    'Lost Origin',
    '043/196',
    'reverse_holofoil',
    'NM',
    2,
    0,
  ],
  [
    '512036',
    'Charmander',
    'sv-black-star-promos',
    'SV Black Star Promos',
    '044',
    'holofoil',
    'NM',
    1,
    0,
  ],
];

const seedJapanesePokemonSkus: SeedSku[] = [
  [
    '566488',
    'Snorlax',
    'SV2a',
    'Pokémon Card 151',
    '143/165',
    'normal',
    'NM',
    1,
    0,
  ],
  [
    '566685',
    'Snorlax (Poké Ball Pattern)',
    'SV2a',
    'Pokémon Card 151',
    '143/165',
    'holofoil',
    'NM',
    1,
    1,
  ],
  [
    '566838',
    'Snorlax (Master Ball Pattern)',
    'SV2a',
    'Pokémon Card 151',
    '143/165',
    'holofoil',
    'NM',
    1,
    0,
  ],
];

interface FakeUnit {
  sequence_number: number;
  status: UnitStatus;
  photos: string[];
  created_at: number;
  updated_at: number | null;
}

const SEEDED_UNIT_PHOTO_URL =
  "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='40' height='40'%3E%3Crect width='100%25' height='100%25' fill='%23868e96'/%3E%3C/svg%3E";

interface FakeSku {
  sku_id: string;
  game: GameId;
  external_id: string;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
  suggested_price: string;
  units: FakeUnit[];
}

function createSeedState(): FakeSku[] {
  let unitIndex = 0;
  const createdAt = Math.floor(Date.now() / 1000);
  const skus = seedSkus.map(
    ([
      externalId,
      name,
      setCode,
      setName,
      collectorNumber,
      finish,
      condition,
      inStockCount,
      reservedCount,
      soldCount = 0,
    ]) => {
      const units: FakeUnit[] = [];
      for (let i = 0; i < inStockCount + reservedCount + soldCount; i += 1) {
        // stride 37 is coprime with 600, scattering units across blocks A0-A5
        units.push({
          sequence_number: (unitIndex * 37) % 600,
          status: 'in_stock',
          photos: [],
          created_at: createdAt,
          updated_at: null,
        });
        unitIndex += 1;
      }
      units.sort((a, b) => a.sequence_number - b.sequence_number);
      // pulls and reservations take the forward-most units, in that order
      for (let i = 0; i < soldCount; i += 1) {
        units[i].status = 'sold';
      }
      for (let i = soldCount; i < soldCount + reservedCount; i += 1) {
        units[i].status = 'reserved';
      }
      const suggestedPrice = formatPrice(30 + ((unitIndex * 37) % 20) * 25);
      return {
        sku_id: crypto.randomUUID(),
        game: MAGIC_THE_GATHERING.id,
        external_id: externalId,
        name,
        set_code: setCode,
        set_name: setName,
        collector_number: collectorNumber,
        finish,
        condition,
        suggested_price: suggestedPrice,
        units,
      };
    },
  );
  const doublingSeason = skus.find((sku) => sku.name === 'Doubling Season');
  const photographed = doublingSeason?.units.find(
    (unit) => unit.status === 'in_stock',
  );
  if (!photographed) {
    throw new Error('expected a seeded in-stock Doubling Season unit');
  }
  photographed.photos = ['fake-unit-photo-1'];
  const createPokemonSkus = (game: GameId, seed: SeedSku[]): FakeSku[] => {
    let pokemonUnitIndex = 0;
    return seed.map(
      ([
        tcgplayerId,
        name,
        setCode,
        setName,
        collectorNumber,
        finish,
        condition,
        inStockCount,
        reservedCount,
        soldCount = 0,
      ]) => {
        const units: FakeUnit[] = [];
        for (let i = 0; i < inStockCount + reservedCount + soldCount; i += 1) {
          units.push({
            sequence_number: pokemonUnitIndex,
            status: 'in_stock',
            photos: [],
            created_at: createdAt,
            updated_at: null,
          });
          pokemonUnitIndex += 1;
        }
        for (let i = 0; i < soldCount; i += 1) {
          units[i].status = 'sold';
        }
        for (let i = soldCount; i < soldCount + reservedCount; i += 1) {
          units[i].status = 'reserved';
        }
        const suggestedPrice = formatPrice(3.5 + pokemonUnitIndex);
        return {
          sku_id: crypto.randomUUID(),
          game,
          external_id: tcgplayerId,
          name,
          set_code: setCode,
          set_name: setName,
          collector_number: collectorNumber,
          finish,
          condition,
          suggested_price: suggestedPrice,
          units,
        };
      },
    );
  };
  const pokemonSkus = createPokemonSkus(POKEMON_ENGLISH.id, seedPokemonSkus);
  const japanesePokemonSkus = createPokemonSkus(
    POKEMON_JAPANESE.id,
    seedJapanesePokemonSkus,
  );
  const masterBallSnorlax = japanesePokemonSkus.find(
    (sku) => sku.external_id === '566838',
  );
  if (!masterBallSnorlax) {
    throw new Error('expected a seeded Master Ball Snorlax');
  }
  masterBallSnorlax.suggested_price = '25.00';
  return [...skus, ...pokemonSkus, ...japanesePokemonSkus];
}

function deriveBlock(sequenceNumber: number): string {
  const block = Math.floor(sequenceNumber / 100);
  const letter = String.fromCharCode(
    'A'.charCodeAt(0) + Math.floor(block / 100),
  );
  return `${letter}${block % 100}`;
}

function deriveLocation(sequenceNumber: number): string {
  return `${deriveBlock(sequenceNumber)}-${sequenceNumber % 100}`;
}

function toSummary(sku: FakeSku): Sku {
  return {
    sku_id: sku.sku_id,
    game: sku.game,
    external_id: sku.external_id,
    name: sku.name,
    set_code: sku.set_code,
    set_name: sku.set_name,
    collector_number: sku.collector_number,
    finish: sku.finish,
    condition: sku.condition,
    price: Number(sku.suggested_price),
  };
}

function toUnit(unit: FakeUnit): SkuUnit {
  return {
    sequence_number: unit.sequence_number,
    location: deriveLocation(unit.sequence_number),
    status: unit.status,
    photos: [...unit.photos],
    created_at: unit.created_at,
    updated_at: unit.updated_at,
  };
}

function fakeImageUrls(
  externalId: string,
  name = 'Card preview',
  setCode: string | null = 'TCG',
): ImageUrls {
  const colors = ['#dbeafe', '#dcfce7', '#fef3c7', '#ede9fe'];
  const colorIndex =
    [...externalId].reduce(
      (total, character) => total + character.charCodeAt(0),
      0,
    ) % colors.length;
  const cardName = name
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
  const svg = `
    <svg xmlns="http://www.w3.org/2000/svg" width="488" height="680" viewBox="0 0 488 680">
      <rect width="488" height="680" rx="16" fill="#f8f9fa" />
      <rect x="12" y="12" width="464" height="656" rx="12" fill="white" stroke="#ced4da" stroke-width="2" />
      <text x="32" y="51" fill="#212529" font-family="sans-serif" font-size="24" font-weight="700">${cardName}</text>
      <rect x="28" y="72" width="432" height="430" rx="6" fill="${colors[colorIndex]}" />
      <circle cx="244" cy="264" r="108" fill="none" stroke="#ffffff" stroke-opacity=".7" stroke-width="8" />
      <path d="M120 374 208 232l55 80 40-52 66 114H120Z" fill="#ffffff" fill-opacity=".55" />
      <text x="244" y="438" text-anchor="middle" fill="#495057" font-family="sans-serif" font-size="18" font-weight="700" letter-spacing="2">FAKE MODE</text>
      <rect x="28" y="518" width="432" height="106" rx="6" fill="#f1f3f5" stroke="#dee2e6" />
      <text x="44" y="552" fill="#495057" font-family="sans-serif" font-size="16" font-weight="600">Card image preview</text>
      <text x="44" y="586" fill="#868e96" font-family="sans-serif" font-size="14">${setCode?.toUpperCase() ?? 'NO SET CODE'} · Local fixture</text>
    </svg>
  `.trim();
  const image = `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
  return { small: image, normal: image };
}

function browseKey(sku: Sku): string {
  return `${sku.name.toLowerCase()}#${sku.sku_id}`;
}

const APPRAISAL_ROWS_PER_SECOND = 2;

const DISCARD_REASON = 'market price below NZ$0.25 keep threshold';

const SEED_REVIEW_REASONS = [
  'non-English card',
  'unmapped set',
  'unresolvable identity',
];

interface FakeImportRow {
  position: number;
  name: string;
  set_code: string | null;
  set_name: string;
  collector_number: string;
  finish: Finish;
  condition: Condition;
  external_id: string;
  decision: RowDecision;
  decision_reason: string | null;
  market_price: string | null;
  suggested_price: string | null;
  photos: string[];
  sequence_number?: number;
}

type FakeUploadRow = Omit<
  FakeImportRow,
  'position' | 'market_price' | 'suggested_price' | 'photos'
>;

const FAKE_UPLOAD_ROWS: FakeUploadRow[] = [
  {
    name: 'Ponder',
    set_code: 'm12',
    set_name: 'Magic 2012',
    collector_number: '73',
    finish: 'normal',
    condition: 'MP',
    external_id: '81c908ee-e70a-4406-a32d-ab5ab17e67b1',
    decision: 'review',
    decision_reason: 'non-English card',
  },
  {
    name: 'Opt',
    set_code: 'dom',
    set_name: 'Dominaria',
    collector_number: '60',
    finish: 'normal',
    condition: 'LP',
    external_id: '25f2e4d0-effd-4e83-b7aa-1a0d8f120951',
    decision: 'keep',
    decision_reason: null,
  },
  {
    name: 'Opt',
    set_code: 'dom',
    set_name: 'Dominaria',
    collector_number: '60',
    finish: 'normal',
    condition: 'LP',
    external_id: '25f2e4d0-effd-4e83-b7aa-1a0d8f120951',
    decision: 'keep',
    decision_reason: null,
  },
  {
    name: 'Llanowar Elves',
    set_code: 'dom',
    set_name: 'Dominaria',
    collector_number: '168',
    finish: 'normal',
    condition: 'NM',
    external_id: '581b7327-3215-4a4f-b4ae-d9d4002ba882',
    decision: 'keep',
    decision_reason: null,
  },
];

function formatPrice(cents: number): string {
  return (cents / 100).toFixed(2);
}

function normalizePriceFloor(value: string): string {
  const match = /^(\d+)(?:\.(\d{1,2}))?$/.exec(value);
  if (!match) {
    throw new Error(
      'price_floor must be a nonnegative decimal with at most two places',
    );
  }
  const whole = match[1].replace(/^0+(?=\d)/, '');
  return `${whole}.${(match[2] ?? '').padEnd(2, '0')}`;
}

function appraisePrices(
  decision: RowDecision,
  position: number,
): Pick<FakeImportRow, 'market_price' | 'suggested_price'> {
  if (decision === 'review') {
    return { market_price: null, suggested_price: null };
  }
  if (decision === 'discard') {
    // below the NZ$0.25 keep threshold
    return {
      market_price: formatPrice(5 + ((position * 3) % 4) * 5),
      suggested_price: null,
    };
  }
  const marketCents = 30 + ((position * 37) % 20) * 25;
  return {
    market_price: formatPrice(marketCents),
    suggested_price: formatPrice(Math.max(25, marketCents - 5)),
  };
}

interface FakeImport {
  import_id: string;
  game: GameId;
  filename: string | null;
  status: ImportStatus;
  rows: FakeImportRow[];
  created_at_ms: number;
  confirmation_poll_count?: number;
}

interface FakeSift extends SiftDetail {
  created_at_ms: number;
}

function createFakeSiftRow(
  position: number,
  name: string,
  setCode: string,
  setName: string,
  collectorNumber: string,
  externalId: string,
  purchasePrice: string | null,
  finish: Finish = 'normal',
): SiftRow {
  return {
    position,
    name,
    set_code: setCode,
    set_name: setName,
    collector_number: collectorNumber,
    finish,
    external_id: externalId,
    purchase_price: purchasePrice,
    image_urls: fakeImageUrls(externalId, name, setCode),
  };
}

function createMixedPriceSiftRows(): SiftRow[] {
  const rows = [
    createFakeSiftRow(
      1,
      'Ponder',
      'm12',
      'Magic 2012',
      '73',
      'fake-sift-ponder',
      '0.11',
    ),
    createFakeSiftRow(
      2,
      'Opt',
      'dom',
      'Dominaria',
      '60',
      'fake-sift-opt',
      '0.25',
    ),
    createFakeSiftRow(
      3,
      'Llanowar Elves',
      'dom',
      'Dominaria',
      '168',
      'fake-sift-llanowar-elves',
      '0.55',
      'foil',
    ),
    createFakeSiftRow(
      4,
      'Sol Ring',
      'cmm',
      'Commander Masters',
      '396',
      'fake-sift-sol-ring',
      '2.10',
    ),
    createFakeSiftRow(
      5,
      'Arcane Signet',
      'cmm',
      'Commander Masters',
      '388',
      'fake-sift-arcane-signet',
      '0.13',
    ),
    createFakeSiftRow(
      6,
      'Mystic Remora',
      'dmr',
      'Dominaria Remastered',
      '62',
      'fake-sift-mystic-remora',
      null,
    ),
  ];
  for (let position = 7; position <= 30; position += 1) {
    rows.push(
      createFakeSiftRow(
        position,
        `Common Card ${position}`,
        'dmu',
        'Dominaria United',
        String(position),
        `fake-sift-common-${position}`,
        '0.08',
      ),
    );
  }
  return rows;
}

function createAllBelowThresholdSiftRows(): SiftRow[] {
  return [
    createFakeSiftRow(
      1,
      'Island',
      'dmu',
      'Dominaria United',
      '265',
      'fake-sift-island',
      '0.01',
    ),
    createFakeSiftRow(
      2,
      'Opt',
      'dom',
      'Dominaria',
      '60',
      'fake-sift-cheap-opt',
      '0.10',
    ),
    createFakeSiftRow(
      3,
      'Ponder',
      'm12',
      'Magic 2012',
      '73',
      'fake-sift-cheap-ponder',
      null,
    ),
  ];
}

function createSeedSifts(): FakeSift[] {
  const now = Date.now();
  return [
    {
      sift_id: 'fake-sift-1',
      game: 'mtg',
      filename: 'manabox-all-below.csv',
      row_count: 3,
      price_threshold: '0.25',
      price_currency: 'USD',
      created_at: Math.floor((now - 2_000) / 1000),
      rows: createAllBelowThresholdSiftRows(),
      created_at_ms: now - 2_000,
    },
    {
      sift_id: 'fake-sift-2',
      game: 'mtg',
      filename: 'manabox-mixed-prices.csv',
      row_count: 30,
      price_threshold: '0.25',
      price_currency: 'USD',
      created_at: Math.floor((now - 1_000) / 1000),
      rows: createMixedPriceSiftRows(),
      created_at_ms: now - 1_000,
    },
  ];
}

function toSiftSummary(sift: FakeSift): SiftSummary {
  return {
    sift_id: sift.sift_id,
    game: sift.game,
    filename: sift.filename,
    row_count: sift.row_count,
    price_threshold: sift.price_threshold,
    price_currency: sift.price_currency,
    created_at: sift.created_at,
  };
}

function toSiftDetail(sift: FakeSift): SiftDetail {
  return {
    ...toSiftSummary(sift),
    rows: sift.rows.map((row) => ({
      ...row,
      image_urls: { ...row.image_urls },
    })),
  };
}

function createSeedImportRows(count: number): FakeImportRow[] {
  const rows: FakeImportRow[] = [];
  for (let position = 1; position <= count; position += 1) {
    const [
      scryfallId,
      name,
      setCode,
      setName,
      collectorNumber,
      finish,
      condition,
    ] = seedSkus[(position - 1) % seedSkus.length];
    let decision: RowDecision = 'keep';
    let decisionReason: string | null = null;
    if (position % 7 === 0) {
      decision = 'discard';
      decisionReason = DISCARD_REASON;
    } else if (position % 11 === 0) {
      decision = 'review';
      decisionReason =
        SEED_REVIEW_REASONS[(position / 11 - 1) % SEED_REVIEW_REASONS.length];
    }
    rows.push({
      position,
      name,
      set_code: setCode,
      set_name: setName,
      collector_number: collectorNumber,
      finish,
      condition,
      external_id: scryfallId,
      decision,
      decision_reason: decisionReason,
      ...appraisePrices(decision, position),
      photos: [],
    });
  }
  return rows;
}

function createSeedImports(): FakeImport[] {
  const now = Date.now();
  return [
    {
      import_id: 'fake-import-1',
      game: MAGIC_THE_GATHERING.id,
      filename: 'manabox-2026-08-05.csv',
      status: 'confirmed',
      // review rows must be resolved before confirm, so none remain here
      rows: createSeedImportRows(24).map((row) =>
        row.decision === 'review'
          ? { ...row, decision: 'keep' as RowDecision, decision_reason: null }
          : row,
      ),
      created_at_ms: now - 7 * 24 * 60 * 60 * 1000,
    },
    {
      // partway through appraisal at app load; finishes ~10s later
      import_id: 'fake-import-2',
      game: MAGIC_THE_GATHERING.id,
      filename: 'manabox-2026-08-12.csv',
      status: 'appraising',
      rows: createSeedImportRows(40),
      created_at_ms: now - 10_000,
    },
    {
      import_id: 'fake-import-3',
      game: MAGIC_THE_GATHERING.id,
      filename: 'manabox-2026-08-19.csv',
      status: 'review',
      rows: [
        {
          position: 1,
          name: 'Doubling Season',
          set_code: 'bbd',
          set_name: 'Battlebond',
          collector_number: '195',
          finish: 'normal',
          condition: 'NM',
          external_id: '29ba5a2d-d787-4214-8cd7-7f2bcea938f8',
          decision: 'keep',
          decision_reason: null,
          market_price: '62.00',
          suggested_price: '60.00',
          photos: [],
        },
        {
          position: 2,
          name: 'Llanowar Elves',
          set_code: 'dom',
          set_name: 'Dominaria',
          collector_number: '168',
          finish: 'normal',
          condition: 'NM',
          external_id: '581b7327-3215-4a4f-b4ae-d9d4002ba882',
          decision: 'keep',
          decision_reason: null,
          market_price: '0.30',
          suggested_price: '0.25',
          photos: [],
        },
        {
          position: 3,
          name: 'Opt',
          set_code: 'dom',
          set_name: 'Dominaria',
          collector_number: '60',
          finish: 'normal',
          condition: 'NM',
          external_id: '25f2e4d0-effd-4e83-b7aa-1a0d8f120951',
          decision: 'discard',
          decision_reason: DISCARD_REASON,
          market_price: '0.10',
          suggested_price: null,
          photos: [],
        },
      ],
      created_at_ms: now - 24 * 60 * 60 * 1000,
    },
  ];
}

function appraisedCount(importRecord: FakeImport): number {
  if (importRecord.status !== 'appraising') {
    return importRecord.rows.length;
  }
  const elapsedMs = Math.max(0, Date.now() - importRecord.created_at_ms);
  return Math.min(
    importRecord.rows.length,
    Math.floor((elapsedMs / 1000) * APPRAISAL_ROWS_PER_SECOND),
  );
}

function progressAppraisal(importRecord: FakeImport): void {
  if (
    importRecord.status === 'appraising' &&
    appraisedCount(importRecord) >= importRecord.rows.length
  ) {
    importRecord.status = 'review';
  }
}

function toImportSummary(importRecord: FakeImport): ImportSummary {
  return {
    import_id: importRecord.import_id,
    game: importRecord.game,
    filename: importRecord.filename,
    status: importRecord.status,
    row_count: importRecord.rows.length,
    created_at: Math.floor(importRecord.created_at_ms / 1000),
  };
}

function needsPhotos(row: FakeImportRow): boolean {
  return (
    row.decision === 'keep' &&
    row.suggested_price != null &&
    Number(row.suggested_price) >= 20 &&
    row.photos.length === 0
  );
}

function toImportRow(row: FakeImportRow, revealed: boolean): ImportRow {
  return {
    position: row.position,
    name: row.name,
    set_code: row.set_code,
    set_name: row.set_name,
    collector_number: row.collector_number,
    finish: row.finish,
    condition: row.condition,
    external_id: row.external_id,
    decision: revealed ? row.decision : null,
    decision_reason: revealed ? row.decision_reason : null,
    market_price: revealed ? row.market_price : null,
    suggested_price: revealed ? row.suggested_price : null,
    photos: [...row.photos],
    needs_photos: revealed && needsPhotos(row),
  };
}

function totalSuggestedPrice(importRecord: FakeImport): string {
  const appraised = appraisedCount(importRecord);
  const totalCents = importRecord.rows.reduce((sum, row, index) => {
    if (
      index >= appraised ||
      row.decision !== 'keep' ||
      row.suggested_price == null
    ) {
      return sum;
    }
    return sum + Math.round(Number(row.suggested_price) * 100);
  }, 0);
  return (totalCents / 100).toFixed(2);
}

function buildPlacementInstructions(
  importRecord: FakeImport,
): PlacementInstruction[] {
  const keepRows = importRecord.rows
    .filter((row) => row.decision === 'keep')
    .sort((first, second) => {
      const firstSequenceNumber = first.sequence_number ?? -first.position;
      const secondSequenceNumber = second.sequence_number ?? -second.position;
      return firstSequenceNumber - secondSequenceNumber;
    });
  const instructions: PlacementInstruction[] = [];
  let index = 0;
  while (index < keepRows.length) {
    const firstRow = keepRows[index];
    const firstSequenceNumber = firstRow.sequence_number ?? index;
    const block = Math.floor(firstSequenceNumber / 100);
    let endIndex = index;
    while (endIndex + 1 < keepRows.length) {
      const nextRow = keepRows[endIndex + 1];
      const nextSequenceNumber = nextRow.sequence_number ?? endIndex + 1;
      const currentSequenceNumber =
        keepRows[endIndex].sequence_number ?? endIndex;
      if (
        nextSequenceNumber !== currentSequenceNumber + 1 ||
        Math.floor(nextSequenceNumber / 100) !== block
      ) {
        break;
      }
      endIndex += 1;
    }
    const lastRow = keepRows[endIndex];
    const lastSequenceNumber = lastRow.sequence_number ?? endIndex;
    instructions.push({
      block: deriveBlock(block * 100),
      from_location: deriveLocation(firstSequenceNumber),
      to_location: deriveLocation(lastSequenceNumber),
      from_name: firstRow.name,
      to_name: lastRow.name,
      unit_count: endIndex - index + 1,
    });
    index = endIndex + 1;
  }
  return instructions;
}

function toImportDetail(importRecord: FakeImport): ImportDetail {
  const appraised = appraisedCount(importRecord);
  const confirmed = importRecord.status === 'confirmed';
  const keepCount = importRecord.rows.filter(
    (row) => row.decision === 'keep',
  ).length;
  return {
    ...toImportSummary(importRecord),
    total_suggested_price: totalSuggestedPrice(importRecord),
    unit_count: confirmed ? keepCount : null,
    placement_instructions: confirmed
      ? buildPlacementInstructions(importRecord)
      : null,
    rows: importRecord.rows.map((row, index) =>
      toImportRow(row, index < appraised),
    ),
  };
}

const SCAN_ROWS_PER_SECOND = 2;

interface FakeScanSuggestion {
  external_id: string;
  name: string;
  score: number;
}

interface FakeScanRow extends ScanFile {
  scan_position: number;
  uploaded: boolean;
  upload_url: string | null;
  upload_headers: Record<string, string> | null;
  status: ScanRowStatus | null;
  needs_review: boolean;
  suggestions: FakeScanSuggestion[];
  source_url: string | null;
  deleted: boolean;
}

interface FakeScan {
  scan_id: string;
  game: GameId;
  assume_upload_success?: boolean;
  status: ScanStatus;
  condition: Condition;
  finish: Finish;
  import_id: string | null;
  created_at_ms: number;
  identifying_started_at_ms: number | null;
  rows: FakeScanRow[];
  pending_confirmation_rows?: ScanConfirmationRow[];
}

function fakeScanSourceUrl(scanId: string, scanPosition: number): string {
  const colors = ['#dbeafe', '#dcfce7', '#fef3c7', '#fce7f3', '#ede9fe'];
  const color = colors[(scanPosition - 1) % colors.length];
  const label = `${scanId} · ${String(scanPosition).padStart(3, '0')}.jpg`;
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="240" height="336" viewBox="0 0 240 336"><rect width="240" height="336" fill="${color}"/><rect x="12" y="12" width="216" height="312" rx="8" fill="white" stroke="#94a3b8" stroke-width="2"/><text x="24" y="48" fill="#1e293b" font-family="sans-serif" font-size="15" font-weight="700">scanner source</text><text x="24" y="286" fill="#475569" font-family="sans-serif" font-size="11">${label}</text><text x="24" y="305" fill="#64748b" font-family="sans-serif" font-size="10">front JPEG fixture</text></svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

function scanSuggestion(
  externalId: string,
  name: string,
  score: number,
): FakeScanSuggestion {
  return {
    external_id: externalId,
    name,
    score,
  };
}

function createFakeScanRow(
  scanId: string,
  scanPosition: number,
  filename: string,
  uploaded: boolean,
  status: ScanRowStatus | null = null,
  suggestions: FakeScanSuggestion[] = [],
): FakeScanRow {
  return {
    scan_position: scanPosition,
    filename,
    size_bytes: 400_000 + scanPosition * 1_003,
    uploaded,
    upload_url: uploaded
      ? null
      : `fake://scan/${scanId}/${String(scanPosition).padStart(6, '0')}`,
    upload_headers: uploaded ? null : { 'Content-Type': 'image/jpeg' },
    status,
    needs_review: status === 'needs_review',
    suggestions: suggestions.map((suggestion) => ({ ...suggestion })),
    source_url: uploaded ? fakeScanSourceUrl(scanId, scanPosition) : null,
    deleted: false,
  };
}

function createSeedScans(): FakeScan[] {
  const now = Date.now();
  const lightningBolt = scanSuggestion(
    'f29ba16f-c8fb-42fe-aabf-87089cb214a7',
    'Lightning Bolt',
    0.93,
  );
  const llanowarElves = scanSuggestion(
    '6a0b230b-d391-4998-a3f7-7b158a0ec2cd',
    'Llanowar Elves',
    0.87,
  );
  const opt = scanSuggestion(
    '323db259-d35e-467d-9a46-4adcb2fc107c',
    'Opt',
    0.71,
  );
  const counterspell = scanSuggestion(
    '4f616706-ec97-4923-bb1e-11a69fbaa1f8',
    'Counterspell',
    0.96,
  );
  return [
    {
      scan_id: 'fake-scan-uploading',
      game: MAGIC_THE_GATHERING.id,
      status: 'uploading',
      condition: 'NM',
      finish: 'normal',
      import_id: null,
      created_at_ms: now - 15 * 60 * 1000,
      identifying_started_at_ms: null,
      rows: [
        createFakeScanRow('fake-scan-uploading', 1, '001.jpg', true),
        createFakeScanRow('fake-scan-uploading', 2, '002.jpg', false),
        createFakeScanRow('fake-scan-uploading', 3, '003.jpg', true),
      ],
    },
    {
      scan_id: 'fake-scan-identifying',
      game: MAGIC_THE_GATHERING.id,
      status: 'identifying',
      condition: 'LP',
      finish: 'foil',
      import_id: null,
      created_at_ms: now - 30 * 60 * 1000,
      identifying_started_at_ms: now - 1_000,
      rows: [
        {
          ...createFakeScanRow(
            'fake-scan-identifying',
            1,
            '001.jpg',
            true,
            'suggested',
            [lightningBolt],
          ),
        },
        {
          ...createFakeScanRow(
            'fake-scan-identifying',
            2,
            '002.jpg',
            true,
            'needs_review',
            [opt],
          ),
        },
        createFakeScanRow('fake-scan-identifying', 3, '003.jpg', true),
        createFakeScanRow('fake-scan-identifying', 4, '004.jpg', true),
      ],
    },
    {
      scan_id: 'fake-scan-reviewing',
      game: MAGIC_THE_GATHERING.id,
      status: 'reviewing',
      condition: 'MP',
      finish: 'etched',
      import_id: null,
      created_at_ms: now - 24 * 60 * 60 * 1000,
      identifying_started_at_ms: null,
      rows: [
        createFakeScanRow(
          'fake-scan-reviewing',
          1,
          '001.jpg',
          true,
          'suggested',
          [counterspell, lightningBolt],
        ),
        createFakeScanRow(
          'fake-scan-reviewing',
          2,
          '002.jpg',
          true,
          'needs_review',
          [opt],
        ),
        createFakeScanRow(
          'fake-scan-reviewing',
          3,
          '003.jpg',
          true,
          'suggested',
          [llanowarElves],
        ),
      ],
    },
    {
      scan_id: 'fake-scan-confirmed',
      game: MAGIC_THE_GATHERING.id,
      status: 'confirmed',
      condition: 'NM',
      finish: 'normal',
      import_id: 'fake-import-1',
      created_at_ms: now - 2 * 24 * 60 * 60 * 1000,
      identifying_started_at_ms: null,
      rows: [
        createFakeScanRow(
          'fake-scan-confirmed',
          1,
          '001.jpg',
          true,
          'suggested',
          [lightningBolt],
        ),
        createFakeScanRow(
          'fake-scan-confirmed',
          2,
          '002.jpg',
          true,
          'suggested',
          [llanowarElves],
        ),
      ],
    },
  ];
}

function activeScanRows(scan: FakeScan): FakeScanRow[] {
  return scan.rows.filter((row) => !row.deleted);
}

function assumeFakeUploads(scan: FakeScan): void {
  if (!scan.assume_upload_success || scan.status !== 'uploading') {
    return;
  }
  for (const row of activeScanRows(scan)) {
    row.uploaded = true;
    row.upload_url = null;
    row.upload_headers = null;
    row.source_url = fakeScanSourceUrl(scan.scan_id, row.scan_position);
  }
}

function progressFakeScan(scan: FakeScan): void {
  if (
    scan.status !== 'identifying' ||
    scan.identifying_started_at_ms === null
  ) {
    return;
  }
  const elapsedMs = Math.max(0, Date.now() - scan.identifying_started_at_ms);
  const processedCount = Math.min(
    activeScanRows(scan).length,
    Math.floor((elapsedMs / 1000) * SCAN_ROWS_PER_SECOND),
  );
  const rows = activeScanRows(scan);
  for (const [index, row] of rows.entries()) {
    if (index >= processedCount || row.status !== null) {
      continue;
    }
    row.status = index % 3 === 1 ? 'needs_review' : 'suggested';
    row.needs_review = row.status === 'needs_review';
    if (scan.game === POKEMON_ENGLISH.id) {
      const externalId = scan.finish === 'holofoil' ? '124026' : '226395';
      row.suggestions = [scanSuggestion(externalId, 'Charizard', 0.9)];
    } else if (scan.game === POKEMON_JAPANESE.id) {
      const externalId = scan.finish === 'holofoil' ? '566685' : '566488';
      const name =
        scan.finish === 'holofoil' ? 'Snorlax (Poké Ball Pattern)' : 'Snorlax';
      row.suggestions = [scanSuggestion(externalId, name, 0.9)];
    } else if (scan.game === POKEMON_CHINESE.id) {
      const externalId =
        scan.finish === 'holofoil'
          ? 'pkcn_151c-001:151_C_MBP_foil'
          : 'pkcn_151c-001:151_C_standard_normal';
      row.suggestions = [scanSuggestion(externalId, 'Bulbasaur', 0.9)];
    } else {
      row.suggestions = [
        scanSuggestion(
          index % 2 === 0
            ? 'f29ba16f-c8fb-42fe-aabf-87089cb214a7'
            : '6a0b230b-d391-4998-a3f7-7b158a0ec2cd',
          index % 2 === 0 ? 'Lightning Bolt' : 'Llanowar Elves',
          index % 3 === 1 ? 0.61 : 0.9,
        ),
      ];
    }
    row.source_url = fakeScanSourceUrl(scan.scan_id, row.scan_position);
  }
  if (processedCount >= rows.length) {
    scan.status = 'reviewing';
    scan.identifying_started_at_ms = null;
  }
}

function toScanSummary(scan: FakeScan): ScanSummary {
  return {
    scan_id: scan.scan_id,
    game: scan.game,
    status: scan.status,
    condition: scan.condition,
    finish: scan.finish,
    row_count: scan.rows.length,
    import_id: scan.import_id,
    created_at: Math.floor(scan.created_at_ms / 1000),
  };
}

function toScanRowUpload(row: FakeScanRow): ScanRowUpload {
  return {
    scan_position: row.scan_position,
    filename: row.filename,
    size_bytes: row.size_bytes,
    uploaded: row.uploaded,
    upload_url: row.upload_url,
    upload_headers: row.upload_headers ? { ...row.upload_headers } : null,
  };
}

function toScanRow(game: GameId, row: FakeScanRow): ScanRow {
  return {
    scan_position: row.scan_position,
    filename: row.filename,
    size_bytes: row.size_bytes,
    uploaded: row.uploaded,
    status: row.status,
    needs_review: row.needs_review,
    suggestions: row.suggestions.map((suggestion) => {
      const card = FAKE_CATALOG_CARDS.find(
        (candidate) =>
          candidate.game === game &&
          candidate.external_id === suggestion.external_id,
      );
      if (!card) {
        throw new Error('card not found');
      }
      return { score: suggestion.score, card: copyCatalogCard(card) };
    }),
    source_url: row.source_url,
  };
}

function toScanDetail(scan: FakeScan): ScanDetail {
  progressFakeScan(scan);
  return {
    ...toScanSummary(scan),
    rows: activeScanRows(scan).map((row) => toScanRow(scan.game, row)),
  };
}

interface FakeOrderUnitRef {
  sku_id: string;
  sequence_number: number;
}

interface FakeOrderLine {
  sku_id: string;
  quantity: number;
  price: string;
  listed_price: string | null;
}

interface FakeOrder {
  order_id: string;
  state: OrderState;
  accepted_at: number;
  delivery_mode: string;
  buyer_name: string | null;
  buyer_address: BuyerAddress | null;
  postage_option: string | null;
  total_price: string;
  units: FakeOrderUnitRef[];
  lines: FakeOrderLine[];
}

function createSeedOrders(skus: FakeSku[]): FakeOrder[] {
  const now = Math.floor(Date.now() / 1000);
  const unitsOf = (
    name: string,
    finish: Finish,
    condition: Condition,
    status: UnitStatus,
  ): FakeOrderUnitRef[] => {
    const sku = skus.find(
      (candidate) =>
        candidate.name === name &&
        candidate.finish === finish &&
        candidate.condition === condition,
    );
    if (!sku) {
      throw new Error(`missing seed SKU: ${name}`);
    }
    return sku.units
      .filter((unit) => unit.status === status)
      .map((unit) => ({
        sku_id: sku.sku_id,
        sequence_number: unit.sequence_number,
      }));
  };

  const lineOf = (
    units: FakeOrderUnitRef[],
    price: string,
    listedPrice: string | null,
  ): FakeOrderLine => ({
    sku_id: units[0].sku_id,
    quantity: units.length,
    price,
    listed_price: listedPrice,
  });

  const aboveListUnits = {
    signet: unitsOf('Arcane Signet', 'normal', 'NM', 'reserved'),
    rift: unitsOf('Cyclonic Rift', 'normal', 'LP', 'reserved'),
    dockside: unitsOf('Dockside Extortionist', 'normal', 'LP', 'reserved'),
    greaves: unitsOf('Lightning Greaves', 'normal', 'NM', 'reserved'),
    crypt: unitsOf('Mana Crypt', 'normal', 'NM', 'reserved'),
    study: unitsOf('Rhystic Study', 'normal', 'NM', 'reserved'),
  };
  const discountedUnits = {
    solRing: unitsOf('Sol Ring', 'normal', 'NM', 'reserved'),
    aberration: unitsOf('Elvish Aberration', 'normal', 'NM', 'reserved'),
    abomasnow: unitsOf('Abomasnow', 'normal', 'NM', 'reserved'),
    japaneseSnorlax: unitsOf(
      'Snorlax (Poké Ball Pattern)',
      'holofoil',
      'NM',
      'reserved',
    ),
  };
  const atListUnits = unitsOf('Hellkite Tyrant', 'normal', 'NM', 'sold');
  const legacyUnits = unitsOf('Counterspell', 'normal', 'NM', 'in_stock').slice(
    0,
    1,
  );

  return [
    {
      order_id: '83663',
      state: 'awaiting_payment',
      accepted_at: now - 2 * 60 * 60,
      delivery_mode: 'DELIVERY',
      buyer_name: 'Mira Quasar (velvet-otter)',
      buyer_address: {
        line1: '7315 Marble Comet Drive',
        line2: null,
        suburb: 'Glintmere',
        city: 'Cloudmere',
        post_code: '0000',
        country: 'ZZ',
      },
      postage_option: 'Economy Tracked',
      total_price: '479.90',
      units: [
        ...aboveListUnits.signet,
        ...aboveListUnits.rift,
        ...aboveListUnits.dockside,
        ...aboveListUnits.greaves,
        ...aboveListUnits.crypt,
        ...aboveListUnits.study,
      ],
      lines: [
        lineOf(aboveListUnits.signet, '2.00', '1.50'),
        lineOf(aboveListUnits.rift, '90.00', '80.00'),
        lineOf(aboveListUnits.dockside, '90.00', '80.00'),
        lineOf(aboveListUnits.greaves, '12.00', '10.00'),
        lineOf(aboveListUnits.crypt, '220.00', '200.00'),
        lineOf(aboveListUnits.study, '65.90', '60.00'),
      ],
    },
    {
      order_id: '83647',
      state: 'to_pick',
      accepted_at: now - 24 * 60 * 60,
      delivery_mode: 'PICKUP',
      buyer_name: 'Rook Nimbus (copper-fox)',
      buyer_address: null,
      postage_option: null,
      total_price: '30.90',
      units: [
        ...discountedUnits.solRing,
        ...discountedUnits.aberration,
        ...discountedUnits.abomasnow,
        ...discountedUnits.japaneseSnorlax,
      ],
      lines: [
        lineOf(discountedUnits.solRing, '8.00', '5.00'),
        lineOf(discountedUnits.aberration, '2.90', '3.00'),
        lineOf(discountedUnits.abomasnow, '8.00', '7.00'),
        lineOf(discountedUnits.japaneseSnorlax, '12.00', '11.00'),
      ],
    },
    {
      order_id: '83611',
      state: 'fulfilled',
      accepted_at: now - 3 * 24 * 60 * 60,
      delivery_mode: 'DELIVERY',
      buyer_name: 'Tavi Stardust (mossy-comet)',
      buyer_address: {
        line1: '18 Paper Moon Circuit',
        line2: 'Unit 7',
        suburb: 'Pixelhollow',
        city: 'Fableton',
        post_code: '0001',
        country: 'ZZ',
      },
      postage_option: 'Courier',
      total_price: '8.50',
      units: atListUnits,
      lines: [lineOf(atListUnits, '8.50', '8.50')],
    },
    {
      order_id: '83598',
      state: 'voided',
      accepted_at: now - 5 * 24 * 60 * 60,
      delivery_mode: 'PICKUP',
      // ingested before fulfillment details existed
      buyer_name: null,
      buyer_address: null,
      postage_option: null,
      total_price: '4.20',
      // the void released this unit back to stock; ingested before listed_price
      units: legacyUnits,
      lines: [lineOf(legacyUnits, '4.20', null)],
    },
  ];
}

function itemsTotalPrice(lines: FakeOrderLine[]): string | null {
  if (lines.length === 0) {
    return null;
  }
  const cents = lines.reduce(
    (sum, line) => sum + Math.round(Number(line.price) * 100),
    0,
  );
  return (cents / 100).toFixed(2);
}

function listedTotalPrice(lines: FakeOrderLine[]): string | null {
  if (lines.length === 0 || lines.some((line) => line.listed_price == null)) {
    return null;
  }
  const cents = lines.reduce(
    (sum, line) =>
      sum + Math.round(Number(line.listed_price) * 100) * line.quantity,
    0,
  );
  return (cents / 100).toFixed(2);
}

function toOrderSummary(order: FakeOrder): OrderSummary {
  return {
    order_id: order.order_id,
    state: order.state,
    accepted_at: order.accepted_at,
    delivery_mode: order.delivery_mode,
    total_price: order.total_price,
    items_total_price: itemsTotalPrice(order.lines),
    listed_total_price: listedTotalPrice(order.lines),
    unit_count: order.units.length,
  };
}

const PUBLISH_SKUS_PER_SECOND = 2;
const REPRICING_BATCH_SIZE = 100;
const FAKE_FETCHTCG_USERNAME = 'fake-seller';
const FAKE_RIVAL_USERNAME = 'fake-rival';

interface FakePublishRun {
  worklist: string[];
  status: 'running' | 'succeeded';
  started_at_ms: number;
  finished_at_ms: number | null;
  cleared_count: number;
}

interface FakeRepricingRun {
  status: RepricingStatus;
  processed_sku_count: number;
  worklist: string[];
  started_at_ms: number;
  finished_at_ms: number | null;
}

function fakeRepricingPrice(sku: FakeSku, priceFloor: string): string {
  let hash = 0;
  for (const character of sku.sku_id) {
    hash = (hash * 31 + character.charCodeAt(0)) >>> 0;
  }
  const rivalPriceCents = 50 + (hash % 5000);
  const listings = [
    { seller: FAKE_FETCHTCG_USERNAME, price: Number(sku.suggested_price) },
    { seller: FAKE_RIVAL_USERNAME, price: (rivalPriceCents - 5) / 100 },
  ];
  const lowestRivalPrice = Math.min(
    ...listings
      .filter((listing) => listing.seller !== FAKE_FETCHTCG_USERNAME)
      .map((listing) => listing.price),
  );
  return Math.max(Number(priceFloor), lowestRivalPrice).toFixed(2);
}

function publishedCount(run: FakePublishRun): number {
  if (run.status !== 'running') {
    return run.worklist.length;
  }
  const elapsedMs = Math.max(0, Date.now() - run.started_at_ms);
  return Math.min(
    run.worklist.length,
    Math.floor((elapsedMs / 1000) * PUBLISH_SKUS_PER_SECOND),
  );
}

interface BlockUnit {
  sequence_number: number;
  status: UnitStatus;
  sku: FakeSku;
}

function toNeighborCard(unit: BlockUnit | null): OrderNeighborCard | null {
  if (!unit) {
    return null;
  }
  return {
    name: unit.sku.name,
    set_code: unit.sku.set_code,
    set_name: unit.sku.set_name,
    collector_number: unit.sku.collector_number,
    finish: unit.sku.finish,
    condition: unit.sku.condition,
  };
}

// mirrors the backend: a snapshot of the box at read time where sold and
// removed units are gone and in-stock and reserved units still occupy slots
function computeBlockPosition(
  allUnits: BlockUnit[],
  game: GameId,
  sequenceNumber: number,
): Pick<OrderUnit, 'current_location' | 'previous_card' | 'next_card'> {
  const block = Math.floor(sequenceNumber / 100);
  let offset = 0;
  let previous: BlockUnit | null = null;
  let next: BlockUnit | null = null;
  for (const unit of allUnits) {
    if (
      unit.sequence_number === sequenceNumber ||
      unit.sku.game !== game ||
      Math.floor(unit.sequence_number / 100) !== block ||
      unit.status === 'sold' ||
      unit.status === 'removed'
    ) {
      continue;
    }
    if (unit.sequence_number < sequenceNumber) {
      offset += 1;
      if (!previous || previous.sequence_number < unit.sequence_number) {
        previous = unit;
      }
    } else if (!next || next.sequence_number > unit.sequence_number) {
      next = unit;
    }
  }
  return {
    current_location: `${deriveBlock(sequenceNumber)}-${offset}`,
    previous_card: toNeighborCard(previous),
    next_card: toNeighborCard(next),
  };
}

function perUnitPrice(line: FakeOrderLine): string {
  const cents = Math.round(Number(line.price) * 100);
  return (Math.round(cents / line.quantity) / 100).toFixed(2);
}

function toOrderDetail(order: FakeOrder, skus: FakeSku[]): OrderDetail {
  const allUnits: BlockUnit[] = skus.flatMap((sku) =>
    sku.units.map((unit) => ({
      sequence_number: unit.sequence_number,
      status: unit.status,
      sku,
    })),
  );
  const unitPriceBySkuId = new Map(
    order.lines.map((line) => [line.sku_id, perUnitPrice(line)]),
  );
  const units: OrderUnit[] = order.units
    .map((ref) => {
      const sku = skus.find((candidate) => candidate.sku_id === ref.sku_id);
      if (!sku) {
        throw new Error('Not Found');
      }
      return {
        game: sku.game,
        sequence_number: ref.sequence_number,
        location:
          order.state === 'to_pick'
            ? deriveLocation(ref.sequence_number)
            : null,
        name: sku.name,
        external_id: sku.external_id,
        image_urls: fakeImageUrls(sku.external_id),
        set_code: sku.set_code,
        set_name: sku.set_name,
        collector_number: sku.collector_number,
        finish: sku.finish,
        condition: sku.condition,
        price: unitPriceBySkuId.get(ref.sku_id) ?? null,
        ...(order.state === 'to_pick'
          ? computeBlockPosition(allUnits, sku.game, ref.sequence_number)
          : {
              current_location: null,
              previous_card: null,
              next_card: null,
            }),
      };
    })
    .sort(
      (a, b) =>
        a.game.localeCompare(b.game) || a.sequence_number - b.sequence_number,
    );
  const lines: OrderLine[] = order.lines.map((line) => {
    const sku = skus.find((candidate) => candidate.sku_id === line.sku_id);
    if (!sku) {
      throw new Error('Not Found');
    }
    return {
      game: sku.game,
      name: sku.name,
      set_code: sku.set_code,
      set_name: sku.set_name,
      collector_number: sku.collector_number,
      finish: sku.finish,
      condition: sku.condition,
      quantity: line.quantity,
      price: line.price,
      listed_price: line.listed_price,
    };
  });
  return {
    ...toOrderSummary(order),
    buyer_name: order.buyer_name,
    buyer_address: order.buyer_address,
    postage_option: order.postage_option,
    lines,
    units,
  };
}

export function createFakeClient(): ApiClient {
  const skus = createSeedState();
  const importRecords = createSeedImports();
  const importOperations = new Map<string, CreateImportResponse>();
  const siftRecords = createSeedSifts();
  const siftOperations = new Map<string, CreateSiftResponse>();
  const photoUrls = new Map<string, string>([
    ['fake-unit-photo-1', SEEDED_UNIT_PHOTO_URL],
  ]);
  const scans = createSeedScans();
  const orders = createSeedOrders(skus);
  let importCounter = importRecords.length;
  let siftCounter = siftRecords.length;
  let scanCounter = scans.length + 1;
  let photoCounter = 0;
  // fake intake starts after each game's independently seeded stock
  const fakeSeedSequenceNumberByGame: Partial<Record<GameId, number>> = {
    [MAGIC_THE_GATHERING.id]: 600,
    [POKEMON_ENGLISH.id]: 5,
  };
  const nextSequenceNumberByGame = new Map<GameId, number>(
    FAKE_GAMES.map(({ id }) => {
      const sequences = skus
        .filter((sku) => sku.game === id)
        .flatMap((sku) => sku.units.map((unit) => unit.sequence_number));
      const nextSeedSequenceNumber =
        sequences.length === 0 ? 0 : Math.max(...sequences) + 1;
      return [
        id,
        Math.max(nextSeedSequenceNumber, fakeSeedSequenceNumberByGame[id] ?? 0),
      ];
    }),
  );
  // every 4th seed SKU starts dirty so the pending publish badge is non-zero
  const dirtySkuIds = new Set<string>(
    skus.filter((_, index) => index % 4 === 0).map((sku) => sku.sku_id),
  );
  let publishRun: FakePublishRun | null = null;
  let repricingRun: FakeRepricingRun | null = null;
  let orderSettings: OrderSettingsResponse = {
    track_orders_after: null,
  };
  let fetchTcgAccount: GetFetchTcgAccountResponse | null = null;
  let pricing: PricingResponse = { price_floor: '0.25' };
  let reportGeneratedAt = Math.floor(Date.now() / 1000) - 3600;
  let reportStale = false;
  let reportGeneration: GenerationStatus | null = {
    status: 'succeeded',
    error: null,
    started_at: reportGeneratedAt - 100,
    finished_at: reportGeneratedAt,
  };

  const progressFakeScanConfirmation = (scan: FakeScan): void => {
    const orderedRows = scan.pending_confirmation_rows;
    if (scan.status !== 'confirming' || !orderedRows) {
      return;
    }
    const importRows: FakeImportRow[] = orderedRows.map((row, index) => {
      const card = FAKE_CATALOG_CARDS.find(
        (candidate) =>
          candidate.game === scan.game &&
          candidate.external_id === row.external_id,
      );
      if (!card) {
        throw new Error(`catalog printing not found: ${row.external_id}`);
      }
      if (!card.available_finishes.includes(scan.finish)) {
        throw new Error(
          `catalog printing does not support finish ${scan.finish}: ${row.external_id}`,
        );
      }
      const prices =
        scan.game === POKEMON_JAPANESE.id && row.external_id === '566838'
          ? { market_price: '30.00', suggested_price: '25.00' }
          : appraisePrices('keep', index + 1);
      return {
        position: index + 1,
        name: card.name,
        set_code: card.set_code,
        set_name: card.set_name,
        collector_number: card.collector_number,
        finish: scan.finish,
        condition: scan.condition,
        external_id: row.external_id,
        decision: 'keep',
        decision_reason: null,
        ...prices,
        photos: [],
      };
    });
    importCounter += 1;
    const importId = `fake-import-${importCounter}`;
    importRecords.push({
      import_id: importId,
      game: scan.game,
      filename: `${scan.scan_id}.scan`,
      status: 'appraising',
      rows: importRows,
      created_at_ms: Date.now(),
    });
    scan.import_id = importId;
    scan.status = 'confirmed';
    delete scan.pending_confirmation_rows;
  };

  const progressPublish = (): void => {
    if (!publishRun) {
      return;
    }
    const published = publishedCount(publishRun);
    // clear each drained SKU only once so later re-dirtied SKUs stay pending
    for (const skuId of publishRun.worklist.slice(
      publishRun.cleared_count,
      published,
    )) {
      dirtySkuIds.delete(skuId);
    }
    publishRun.cleared_count = Math.max(publishRun.cleared_count, published);
    if (
      publishRun.status === 'running' &&
      published >= publishRun.worklist.length
    ) {
      publishRun.status = 'succeeded';
      publishRun.finished_at_ms =
        publishRun.started_at_ms +
        (publishRun.worklist.length / PUBLISH_SKUS_PER_SECOND) * 1000;
    }
  };

  const progressRepricing = (): void => {
    if (!repricingRun || repricingRun.status !== 'running') {
      return;
    }
    const processedCount = Math.min(
      repricingRun.worklist.length,
      Math.floor((Date.now() - repricingRun.started_at_ms) / 1000) *
        REPRICING_BATCH_SIZE,
    );
    for (const skuId of repricingRun.worklist.slice(
      repricingRun.processed_sku_count,
      processedCount,
    )) {
      const sku = skus.find((candidate) => candidate.sku_id === skuId);
      if (!sku) {
        throw new Error(`SKU not found: ${skuId}`);
      }
      if (sku.units.some((unit) => unit.status === 'in_stock')) {
        sku.suggested_price = fakeRepricingPrice(sku, pricing.price_floor);
        dirtySkuIds.add(skuId);
        reportStale = true;
      }
    }
    repricingRun.processed_sku_count = processedCount;
    if (processedCount >= repricingRun.worklist.length) {
      repricingRun.status = 'succeeded';
      repricingRun.finished_at_ms =
        repricingRun.started_at_ms +
        Math.ceil(repricingRun.worklist.length / REPRICING_BATCH_SIZE) * 1000;
    }
  };

  const toRepricingResponse = (run: FakeRepricingRun): RepricingResponse => ({
    status: run.status,
    processed_sku_count: run.processed_sku_count,
    started_at: Math.floor(run.started_at_ms / 1000),
    finished_at:
      run.finished_at_ms === null
        ? null
        : Math.floor(run.finished_at_ms / 1000),
  });

  const toPublishResponse = (): PublishResponse => {
    if (!publishRun) {
      return {
        status: null,
        published_sku_count: 0,
        started_at: null,
        finished_at: null,
        pending_sku_count: dirtySkuIds.size,
      };
    }
    return {
      status: publishRun.status,
      published_sku_count: publishedCount(publishRun),
      started_at: Math.floor(publishRun.started_at_ms / 1000),
      finished_at:
        publishRun.finished_at_ms === null
          ? null
          : Math.floor(publishRun.finished_at_ms / 1000),
      pending_sku_count: dirtySkuIds.size,
    };
  };

  const getSkuOrThrow = (skuId: string): FakeSku => {
    const sku = skus.find((candidate) => candidate.sku_id === skuId);
    if (!sku) {
      throw new Error('Not Found');
    }
    return sku;
  };

  const getUnitOrThrow = (sku: FakeSku, sequenceNumber: number): FakeUnit => {
    const unit = sku.units.find(
      (candidate) => candidate.sequence_number === sequenceNumber,
    );
    if (!unit) {
      throw new Error('Not Found');
    }
    return unit;
  };

  const getImportOrThrow = (importId: string): FakeImport => {
    const importRecord = importRecords.find(
      (candidate) => candidate.import_id === importId,
    );
    if (!importRecord) {
      throw new Error('Not Found');
    }
    progressAppraisal(importRecord);
    return importRecord;
  };

  const progressImportConfirmation = (importRecord: FakeImport): void => {
    if (importRecord.status !== 'confirming') {
      return;
    }
    if ((importRecord.confirmation_poll_count ?? 0) === 0) {
      importRecord.confirmation_poll_count = 1;
      return;
    }

    const keepRows = [...importRecord.rows]
      .sort((first, second) => second.position - first.position)
      .filter((row) => row.decision === 'keep');
    for (const row of keepRows) {
      const sequenceNumber = nextSequenceNumberByGame.get(importRecord.game);
      if (sequenceNumber === undefined) {
        throw new Error(`Unsupported game: ${importRecord.game}`);
      }
      nextSequenceNumberByGame.set(importRecord.game, sequenceNumber + 1);
      row.sequence_number = sequenceNumber;
      let sku = skus.find(
        (candidate) =>
          candidate.game === importRecord.game &&
          candidate.external_id === row.external_id &&
          candidate.finish === row.finish &&
          candidate.condition === row.condition,
      );
      if (!sku) {
        sku = {
          sku_id: crypto.randomUUID(),
          game: importRecord.game,
          external_id: row.external_id,
          name: row.name,
          set_code: row.set_code,
          set_name: row.set_name,
          collector_number: row.collector_number,
          finish: row.finish,
          condition: row.condition,
          suggested_price: row.suggested_price ?? formatPrice(25),
          units: [],
        };
        skus.push(sku);
      }
      sku.units.push({
        sequence_number: sequenceNumber,
        status: 'in_stock',
        photos: [...row.photos],
        created_at: Math.floor(Date.now() / 1000),
        updated_at: null,
      });
      dirtySkuIds.add(sku.sku_id);
    }
    importRecord.status = 'confirmed';
    reportStale = true;
  };

  const getScanOrThrow = (scanId: string): FakeScan => {
    const scan = scans.find((candidate) => candidate.scan_id === scanId);
    if (!scan) {
      throw new Error('Not Found');
    }
    assumeFakeUploads(scan);
    progressFakeScan(scan);
    return scan;
  };

  const getOrderOrThrow = (orderId: string): FakeOrder => {
    const order = orders.find((candidate) => candidate.order_id === orderId);
    if (!order) {
      throw new Error('Not Found');
    }
    return order;
  };

  return {
    async getGames() {
      return {
        games: FAKE_GAMES.map((game) => ({
          ...game,
          scan_confirmation_name_keywords: [
            ...game.scan_confirmation_name_keywords,
          ],
          scan_confirmation_set_keywords: [
            ...game.scan_confirmation_set_keywords,
          ],
          finishes: game.finishes.map((finish) => ({ ...finish })),
          scan_review_image_regions: game.scan_review_image_regions.map(
            (region) => ({ ...region }),
          ),
        })),
      };
    },

    async getOrderSettings(): Promise<OrderSettingsResponse> {
      return { ...orderSettings };
    },

    async updateOrderSettings(
      update: UpdateOrderSettingsRequest,
    ): Promise<void> {
      if (
        update.track_orders_after !== null &&
        update.track_orders_after !== undefined
      ) {
        orderSettings = { track_orders_after: update.track_orders_after };
      }
    },

    async getFetchTcgAccount(): Promise<GetFetchTcgAccountResponse | null> {
      return fetchTcgAccount ? { ...fetchTcgAccount } : null;
    },

    async updateFetchTcgCredentials(
      _request: UpdateFetchTcgCredentialsRequest,
    ): Promise<UpdateFetchTcgCredentialsResponse> {
      fetchTcgAccount = {
        seller_username: 'demo-seller',
        credentials_updated_at: Math.floor(Date.now() / 1000),
      };
      return { ...fetchTcgAccount };
    },

    async getPricing(): Promise<PricingResponse> {
      return { ...pricing };
    },

    async updatePricing(
      update: UpdatePricingRequest,
    ): Promise<PricingResponse> {
      pricing = { price_floor: normalizePriceFloor(update.price_floor) };
      return { ...pricing };
    },

    async createImport(
      operationId: string,
      game: GameId,
      filename: string | null,
      _csv: string,
    ): Promise<CreateImportResponse> {
      const previous = importOperations.get(operationId);
      if (previous) {
        return { ...previous };
      }
      const gameMetadata = getGame(FAKE_GAMES, game);
      if (!gameMetadata.csv_import_enabled) {
        throw new Error(`CSV import is unavailable for game: ${game}`);
      }
      const rows = FAKE_UPLOAD_ROWS.map((row, index) => {
        const position = index + 1;
        return {
          ...row,
          position,
          ...appraisePrices(row.decision, position),
          photos: [],
        };
      });
      importCounter += 1;
      const importRecord: FakeImport = {
        import_id: `fake-import-${importCounter}`,
        game,
        filename,
        status: 'appraising',
        rows,
        created_at_ms: Date.now(),
      };
      importRecords.push(importRecord);
      const response = { import_id: importRecord.import_id };
      importOperations.set(operationId, response);
      return { ...response };
    },

    async findImports(): Promise<FindImportsResponse> {
      const summaries = [...importRecords]
        .sort((a, b) => b.created_at_ms - a.created_at_ms)
        .map((importRecord) => {
          progressAppraisal(importRecord);
          progressImportConfirmation(importRecord);
          return toImportSummary(importRecord);
        });
      return { imports: summaries, next_continuation: null };
    },

    async getImport(importId: string): Promise<ImportDetail> {
      const importRecord = getImportOrThrow(importId);
      progressImportConfirmation(importRecord);
      return toImportDetail(importRecord);
    },

    async createSift(
      operationId: string,
      game: GameId,
      filename: string | null,
      _csv: string,
      priceThreshold: string,
    ): Promise<CreateSiftResponse> {
      const previous = siftOperations.get(operationId);
      if (previous) {
        return { ...previous };
      }
      const gameMetadata = getGame(FAKE_GAMES, game);
      if (!gameMetadata.sifting_enabled) {
        throw new Error(`Sifting is unavailable for game: ${game}`);
      }

      siftCounter += 1;
      const createdAtMs = Math.max(
        Date.now(),
        siftRecords.reduce(
          (latest, sift) => Math.max(latest, sift.created_at_ms),
          0,
        ) + 1,
      );
      const siftId = `fake-sift-${siftCounter}`;
      const rows = createMixedPriceSiftRows();
      siftRecords.push({
        sift_id: siftId,
        game,
        filename,
        row_count: rows.length,
        price_threshold: priceThreshold,
        price_currency: 'USD',
        created_at: Math.floor(createdAtMs / 1000),
        rows,
        created_at_ms: createdAtMs,
      });
      const response = { sift_id: siftId };
      siftOperations.set(operationId, response);
      return { ...response };
    },

    async findSifts(params?: FindSiftsParams): Promise<FindSiftsResponse> {
      const limit = params?.limit ?? 20;
      if (!Number.isInteger(limit) || limit < 1 || limit > 100) {
        throw new Error('limit must be between 1 and 100');
      }
      const offset = params?.continuation
        ? Number.parseInt(params.continuation, 10)
        : 0;
      if (!Number.isInteger(offset) || offset < 0) {
        throw new Error('invalid continuation');
      }
      const ordered = [...siftRecords].sort(
        (first, second) => second.created_at_ms - first.created_at_ms,
      );
      const page = ordered.slice(offset, offset + limit);
      const nextOffset = offset + page.length;
      return {
        sifts: page.map(toSiftSummary),
        next_continuation:
          nextOffset < ordered.length ? String(nextOffset) : null,
      };
    },

    async getSift(siftId: string): Promise<SiftDetail> {
      const sift = siftRecords.find(
        (candidate) => candidate.sift_id === siftId,
      );
      if (!sift) {
        throw new Error('Not Found');
      }
      return toSiftDetail(sift);
    },

    async findPhotos(request): Promise<FindPhotosResponse> {
      return {
        photos: [...new Set(request.photo_ids)].map((photoId) => ({
          photo_id: photoId,
          url: photoUrls.get(photoId) ?? SEEDED_UNIT_PHOTO_URL,
        })),
      };
    },

    async updateImportRow(
      importId: string,
      position: number,
      condition: Condition,
    ): Promise<void> {
      const importRecord = getImportOrThrow(importId);
      if (importRecord.status !== 'review') {
        throw new Error('import is not in review status');
      }
      const row = importRecord.rows.find((r) => r.position === position);
      if (!row) {
        throw new Error('Not Found');
      }
      row.condition = condition;
    },

    async deleteImportRow(importId: string, position: number): Promise<void> {
      const importRecord = getImportOrThrow(importId);
      if (importRecord.status !== 'review') {
        throw new Error('import is not in review status');
      }
      const index = importRecord.rows.findIndex((r) => r.position === position);
      if (index === -1) {
        throw new Error('Not Found');
      }
      importRecord.rows.splice(index, 1);
    },

    async addRowPhoto(
      importId: string,
      position: number,
      jpeg: Blob,
    ): Promise<void> {
      const importRecord = getImportOrThrow(importId);
      if (importRecord.status !== 'review') {
        throw new Error('import is not in review status');
      }
      const row = importRecord.rows.find((r) => r.position === position);
      if (!row) {
        throw new Error('Not Found');
      }
      if (row.decision !== 'keep') {
        throw new Error('photos can only be created on keep rows');
      }
      if (row.photos.length >= 5) {
        throw new Error('a row may have at most 5 photos');
      }
      photoCounter += 1;
      const photoId = `fake-photo-${photoCounter}`;
      photoUrls.set(photoId, URL.createObjectURL(jpeg));
      row.photos.push(photoId);
    },

    async deleteRowPhoto(
      importId: string,
      position: number,
      photoId: string,
    ): Promise<void> {
      const importRecord = getImportOrThrow(importId);
      if (importRecord.status !== 'review') {
        throw new Error('import is not in review status');
      }
      const row = importRecord.rows.find((r) => r.position === position);
      if (!row) {
        throw new Error('Not Found');
      }
      const photoIndex = row.photos.findIndex((id) => id === photoId);
      if (photoIndex === -1) {
        throw new Error('Not Found');
      }
      row.photos.splice(photoIndex, 1);
      const url = photoUrls.get(photoId);
      if (url?.startsWith('blob:')) {
        URL.revokeObjectURL(url);
      }
      photoUrls.delete(photoId);
    },

    async deleteImport(importId: string): Promise<void> {
      const importRecord = getImportOrThrow(importId);
      if (importRecord.status !== 'review') {
        throw new Error('import is not in a deletable status');
      }
      const index = importRecords.indexOf(importRecord);
      importRecords.splice(index, 1);
    },

    async confirmImport(importId: string): Promise<void> {
      const importRecord = getImportOrThrow(importId);
      if (
        importRecord.status === 'confirming' ||
        importRecord.status === 'confirmed'
      ) {
        return;
      }
      if (importRecord.status !== 'review') {
        throw new Error('import is not in review status');
      }
      const rowsNeedingPhotos = importRecord.rows.filter(needsPhotos).length;
      if (rowsNeedingPhotos > 0) {
        throw new Error(`${rowsNeedingPhotos} rows need photos before confirm`);
      }
      importRecord.status = 'confirming';
      importRecord.confirmation_poll_count = 0;
    },

    async createScan(request: CreateScanRequest): Promise<CreateScanResponse> {
      const game = getGame(FAKE_GAMES, request.game);
      if (!game.scanning_enabled) {
        throw new Error(`Scanning is unavailable for game: ${request.game}`);
      }
      if (!VALID_CONDITIONS.includes(request.condition)) {
        throw new Error('invalid scan condition');
      }
      if (!game.finishes.some((finish) => finish.id === request.finish)) {
        throw new Error('invalid scan finish');
      }
      if (request.files.length < 1 || request.files.length > 200) {
        throw new Error('a scan must contain between 1 and 200 files');
      }
      if (
        request.files.some(
          (file) =>
            file.size_bytes <= 0 || file.size_bytes > MAX_SCAN_FILE_BYTES,
        )
      ) {
        throw new Error('scan files must be between 1 byte and 10 MiB');
      }
      if (request.files.some((file) => !/\.(jpe?g)$/i.test(file.filename))) {
        throw new Error('scan files must be JPEG images');
      }
      const filenames = request.files.map((file) => file.filename);
      if (new Set(filenames).size !== filenames.length) {
        throw new Error('scan filenames must be unique');
      }
      const files = [...request.files].sort((a, b) =>
        compareScanFilenames(a.filename, b.filename),
      );
      const scanId = `fake-scan-${scanCounter}`;
      scanCounter += 1;
      const scan: FakeScan = {
        scan_id: scanId,
        game: request.game,
        assume_upload_success: true,
        status: 'uploading',
        condition: request.condition,
        finish: request.finish,
        import_id: null,
        created_at_ms: Date.now(),
        identifying_started_at_ms: null,
        rows: files.map((file, index) => {
          const row = createFakeScanRow(
            scanId,
            index + 1,
            file.filename,
            false,
          );
          row.size_bytes = file.size_bytes;
          return row;
        }),
      };
      scans.push(scan);
      return {
        scan_id: scan.scan_id,
        rows: activeScanRows(scan).map(toScanRowUpload),
      };
    },

    async findScans(params?: FindScansParams): Promise<FindScansResponse> {
      const offset = params?.continuation
        ? Number.parseInt(params.continuation, 10)
        : 0;
      if (!Number.isInteger(offset) || offset < 0) {
        throw new Error('invalid continuation');
      }
      const ordered = [...scans].sort(
        (a, b) => b.created_at_ms - a.created_at_ms,
      );
      const pageSize = 20;
      const page = ordered.slice(offset, offset + pageSize).map((scan) => {
        progressFakeScan(scan);
        progressFakeScanConfirmation(scan);
        return toScanSummary(scan);
      });
      const nextOffset = offset + page.length;
      return {
        scans: page,
        next_continuation:
          nextOffset < ordered.length ? String(nextOffset) : null,
      };
    },

    async getScan(scanId: string): Promise<ScanDetail> {
      const scan = getScanOrThrow(scanId);
      progressFakeScanConfirmation(scan);
      return toScanDetail(scan);
    },

    async getCard(request: GetCardRequest): Promise<GetCardResponse> {
      const card = FAKE_CATALOG_CARDS.find(
        (candidate) =>
          candidate.game === request.game &&
          candidate.external_id === request.external_id,
      );
      if (!card) {
        throw new Error('card not found');
      }
      return {
        card: copyCatalogCard(card),
        fetchtcg_cards: Object.fromEntries(
          card.available_finishes.map((finish) => [
            finish,
            [
              {
                card_id: `fake-${card.game}-${card.external_id}-${finish}`,
                set_id: `fake-${card.game}-${card.set_name}`,
              },
            ],
          ]),
        ),
      };
    },

    async findCardAlternatives(
      params: FindCardAlternativesRequest,
    ): Promise<FindCardAlternativesResponse> {
      const anchor = FAKE_CATALOG_CARDS.find(
        (candidate) =>
          candidate.game === params.game &&
          candidate.external_id === params.external_id,
      );
      if (!anchor) {
        throw new Error('card not found');
      }
      const cards = FAKE_CATALOG_CARDS.filter(
        (candidate) =>
          candidate.game === params.game &&
          candidate.name === anchor.name &&
          candidate.available_finishes.includes(params.finish),
      );
      const anchorIndex = cards.findIndex(
        (candidate) => candidate.external_id === anchor.external_id,
      );
      if (anchorIndex > 0) {
        cards.unshift(cards.splice(anchorIndex, 1)[0]);
      }
      return catalogPage(
        cards,
        catalogOffset(params.continuation),
        params.limit ?? 20,
      );
    },

    async searchCards(
      request: SearchCardsRequest,
    ): Promise<SearchCardsResponse> {
      const query = request.query.trim().toLowerCase();
      if (query.length < 2 || query.length > 200) {
        throw new Error('query must contain between 2 and 200 characters');
      }
      const limit = request.limit ?? 20;
      if (!Number.isInteger(limit) || limit < 1 || limit > 100) {
        throw new Error('limit must be between 1 and 100');
      }
      const cards = FAKE_CATALOG_CARDS.filter(
        (candidate) =>
          candidate.game === request.game &&
          candidate.available_finishes.includes(request.finish) &&
          candidate.name.toLowerCase().includes(query),
      );
      return catalogPage(cards, catalogOffset(request.continuation), limit);
    },

    async identifyScan(scanId: string): Promise<void> {
      const scan = getScanOrThrow(scanId);
      if (scan.status !== 'uploading') {
        return;
      }
      if (activeScanRows(scan).some((row) => !row.uploaded)) {
        throw new Error(
          'all scan files must be uploaded before identification',
        );
      }
      scan.status = 'identifying';
      scan.identifying_started_at_ms = Date.now();
      for (const row of activeScanRows(scan)) {
        row.status = null;
        row.needs_review = false;
        row.suggestions = [];
      }
    },

    async deleteScanRow(scanId: string, scanPosition: number): Promise<void> {
      const scan = getScanOrThrow(scanId);
      if (scan.status !== 'reviewing') {
        throw new Error('scan is not in a deletable status');
      }
      const row = scan.rows.find(
        (candidate) => candidate.scan_position === scanPosition,
      );
      if (!row || row.deleted) {
        throw new Error('Not Found');
      }
      row.deleted = true;
      row.uploaded = false;
      row.upload_url = null;
      row.upload_headers = null;
      row.source_url = null;
    },

    async confirmScan(
      scanId: string,
      request: ConfirmScanRequest,
    ): Promise<void> {
      const scan = getScanOrThrow(scanId);
      if (scan.status === 'confirmed') {
        return;
      }
      if (scan.status === 'confirming') {
        return;
      }
      if (scan.status !== 'reviewing') {
        throw new Error('scan is not in reviewing status');
      }
      const orderedRows = [...(request.rows ?? [])].sort(
        (a, b) => a.scan_position - b.scan_position,
      );
      const rows = activeScanRows(scan);
      if (
        orderedRows.length === 0 ||
        orderedRows.length !== rows.length ||
        orderedRows.some((row, index) => {
          const source = rows[index];
          return (
            source === undefined ||
            row.scan_position !== source.scan_position ||
            !row.external_id
          );
        })
      ) {
        throw new Error(
          'every retained scan row must be confirmed exactly once',
        );
      }
      scan.pending_confirmation_rows = orderedRows;
      scan.status = 'confirming';
    },

    async deleteScan(scanId: string): Promise<void> {
      const scan = getScanOrThrow(scanId);
      if (scan.status !== 'reviewing') {
        throw new Error('scan is not in a deletable status');
      }
      const index = scans.indexOf(scan);
      scans.splice(index, 1);
    },

    async findSkus(params: FindSkusParams): Promise<FindSkusResponse> {
      const offset = params.continuation ? Number(params.continuation) : 0;
      if (!Number.isInteger(offset) || offset < 0) {
        throw new Error('invalid continuation');
      }
      const search = params.search?.trim().toLowerCase() ?? '';
      const matches = skus
        .map(toSummary)
        .filter(
          (sku) =>
            sku.game === params.game &&
            sku.name.toLowerCase().startsWith(search),
        )
        .sort((a, b) => (browseKey(a) < browseKey(b) ? -1 : 1));
      const limit = params.limit ?? SKU_PAGE_SIZE;
      const page = matches.slice(offset, offset + limit);
      const nextOffset = offset + page.length;
      return {
        skus: page,
        next_continuation:
          nextOffset < matches.length ? String(nextOffset) : null,
      };
    },

    async getSku(skuId: string): Promise<GetSkuResponse> {
      const sku = toSummary(getSkuOrThrow(skuId));
      return { sku, image_urls: fakeImageUrls(sku.external_id) };
    },

    async findUnits({
      sku_id,
      limit = 100,
      continuation,
    }): Promise<FindUnitsResponse> {
      const sku = skus.find((candidate) => candidate.sku_id === sku_id);
      if (!sku) {
        return { units: [], next_continuation: null };
      }
      const offset = continuation == null ? 0 : Number(continuation);
      const allUnits = [...sku.units].sort(
        (first, second) => first.sequence_number - second.sequence_number,
      );
      const page = allUnits.slice(offset, offset + limit);
      const nextOffset = offset + page.length;
      return {
        units: page.filter((unit) => unit.status !== 'removed').map(toUnit),
        next_continuation:
          nextOffset < allUnits.length ? String(nextOffset) : null,
      };
    },

    async deleteUnit(skuId: string, sequenceNumber: number): Promise<void> {
      const sku = getSkuOrThrow(skuId);
      const unit = getUnitOrThrow(sku, sequenceNumber);
      if (unit.status !== 'in_stock') {
        throw new Error('unit is not in stock');
      }
      unit.status = 'removed';
      unit.updated_at = Math.floor(Date.now() / 1000);
      dirtySkuIds.add(sku.sku_id);
      reportStale = true;
    },

    async updateUnit(
      skuId: string,
      sequenceNumber: number,
      condition: Condition,
    ): Promise<UpdateUnitResponse> {
      const sku = getSkuOrThrow(skuId);
      const unit = getUnitOrThrow(sku, sequenceNumber);
      if (unit.status !== 'in_stock') {
        throw new Error('unit is not in stock');
      }
      if (condition === sku.condition) {
        return { sku_id: sku.sku_id };
      }
      let target = skus.find(
        (candidate) =>
          candidate.game === sku.game &&
          candidate.external_id === sku.external_id &&
          candidate.finish === sku.finish &&
          candidate.condition === condition,
      );
      if (!target) {
        target = {
          ...sku,
          sku_id: crypto.randomUUID(),
          condition,
          units: [],
        };
        skus.push(target);
      }
      sku.units = sku.units.filter((candidate) => candidate !== unit);
      target.units.push({
        sequence_number: unit.sequence_number,
        status: 'in_stock',
        photos: [...unit.photos],
        created_at: unit.created_at,
        updated_at: Math.floor(Date.now() / 1000),
      });
      dirtySkuIds.add(sku.sku_id);
      dirtySkuIds.add(target.sku_id);
      reportStale = true;
      return { sku_id: target.sku_id };
    },

    async findOrders(): Promise<FindOrdersResponse> {
      const summaries = [...orders]
        .sort((a, b) => b.accepted_at - a.accepted_at)
        .map(toOrderSummary);
      return { orders: summaries, next_continuation: null };
    },

    async getOrder(orderId: string): Promise<OrderDetail> {
      return toOrderDetail(getOrderOrThrow(orderId), skus);
    },

    async confirmOrder(orderId: string): Promise<void> {
      const order = getOrderOrThrow(orderId);
      if (order.state === 'fulfilled' || order.state === 'fulfilling') {
        return;
      }
      if (order.state !== 'to_pick') {
        throw new Error('order is not ready to pick');
      }

      order.state = 'fulfilling';
      const finishFulfillment = () => {
        for (const ref of order.units) {
          const sku = getSkuOrThrow(ref.sku_id);
          const unit = getUnitOrThrow(sku, ref.sequence_number);
          unit.status = 'sold';
          unit.updated_at = Math.floor(Date.now() / 1000);
        }
        order.state = 'fulfilled';
        reportStale = true;
      };
      window.setTimeout(finishFulfillment, 500);
    },

    async createPublish(): Promise<void> {
      progressPublish();
      if (!publishRun || publishRun.status === 'succeeded') {
        publishRun = {
          worklist: [...dirtySkuIds],
          status: 'running',
          started_at_ms: Date.now(),
          finished_at_ms: null,
          cleared_count: 0,
        };
        // an empty worklist completes immediately
        progressPublish();
      }
    },

    async getPublish(): Promise<PublishResponse> {
      progressPublish();
      return toPublishResponse();
    },

    async createRepricing(): Promise<void> {
      progressRepricing();
      if (
        repricingRun?.status === 'queued' ||
        repricingRun?.status === 'running'
      ) {
        return;
      }
      const worklist = skus.map((sku) => sku.sku_id);
      const now = Date.now();
      repricingRun = {
        status: worklist.length === 0 ? 'succeeded' : 'queued',
        processed_sku_count: 0,
        worklist,
        started_at_ms: now,
        finished_at_ms: worklist.length === 0 ? now : null,
      };
    },

    async getRepricing(): Promise<RepricingResponse | null> {
      if (!repricingRun) {
        return null;
      }
      if (repricingRun.status === 'queued') {
        const response = toRepricingResponse(repricingRun);
        repricingRun.status = 'running';
        return response;
      }
      progressRepricing();
      return toRepricingResponse(repricingRun);
    },

    async getReport(): Promise<ReportResponse> {
      const reportSkuId = (
        externalId: string,
        finish: Finish,
        condition: Condition,
      ) => {
        const sku = skus.find(
          (candidate) =>
            candidate.external_id === externalId &&
            candidate.finish === finish &&
            candidate.condition === condition,
        );
        if (!sku) {
          throw new Error(`Missing fake report SKU for ${externalId}`);
        }
        return sku.sku_id;
      };
      const uniqueCardNames = new Set(
        skus
          .filter(
            (sku) =>
              sku.game === 'mtg' &&
              sku.units.some((unit) => unit.status === 'in_stock'),
          )
          .map((sku) => sku.name),
      ).size;
      const report: Report = {
        totals: {
          inventory_value: '2959.35',
          in_stock_units: 101,
          sku_count: 47,
          reserved_units: 10,
          // consistent with the chart series below: 40 units sold across the
          // visible 12 weeks plus earlier months, revenue equal to the monthly sum
          sold_units: 76,
          revenue_to_date: '1114.75',
          unpriced_units: 0,
        },
        games: [
          {
            game: 'mtg',
            unique_card_names: uniqueCardNames,
            totals: {
              inventory_value: '2894.35',
              in_stock_units: 94,
              sku_count: 41,
              reserved_units: 8,
              sold_units: 76,
              revenue_to_date: '1114.75',
              unpriced_units: 0,
            },
            top_sets: [
              {
                set_code: 'cmr',
                set_name: 'Commander Legends',
                in_stock_units: 11,
              },
              {
                set_code: 'sta',
                set_name: 'Strixhaven Mystical Archive',
                in_stock_units: 8,
              },
              { set_code: 'a25', set_name: 'Masters 25', in_stock_units: 5 },
              {
                set_code: 'chk',
                set_name: 'Champions of Kamigawa',
                in_stock_units: 5,
              },
              {
                set_code: 'msc',
                set_name: 'Marvel Super Heroes Commander',
                in_stock_units: 4,
              },
              { set_code: 'dom', set_name: 'Dominaria', in_stock_units: 3 },
              {
                set_code: 'mh2',
                set_name: 'Modern Horizons 2',
                in_stock_units: 3,
              },
              {
                set_code: 'ema',
                set_name: 'Eternal Masters',
                in_stock_units: 2,
              },
              { set_code: 'm12', set_name: 'Magic 2012', in_stock_units: 2 },
              {
                set_code: 'cmm',
                set_name: 'Commander Masters',
                in_stock_units: 1,
              },
            ],
            price_buckets: [
              { label: '$0.25-$0.50', in_stock_units: 38 },
              { label: '$0.50-$1', in_stock_units: 24 },
              { label: '$1-$2', in_stock_units: 15 },
              { label: '$2-$5', in_stock_units: 9 },
              { label: '$5-$10', in_stock_units: 5 },
              { label: '$10+', in_stock_units: 3 },
            ],
            top_hits: [
              {
                sku_id: reportSkuId(
                  '29ba5a2d-d787-4214-8cd7-7f2bcea938f8',
                  'normal',
                  'NM',
                ),
                name: 'Doubling Season',
                set_code: 'bbd',
                collector_number: '195',
                finish: 'normal',
                condition: 'NM',
                price: '95.00',
                in_stock_units: 1,
              },
              {
                sku_id: reportSkuId(
                  'd5b5d2a7-8185-4df0-a35a-f89c12857f87',
                  'normal',
                  'LP',
                ),
                name: 'Sylvan Library',
                set_code: 'ema',
                collector_number: '187',
                finish: 'normal',
                condition: 'LP',
                price: '48.50',
                in_stock_units: 1,
              },
              {
                sku_id: reportSkuId(
                  '205c4689-8b02-4d40-9274-3c1fcafa8b82',
                  'normal',
                  'LP',
                ),
                name: 'Cyclonic Rift',
                set_code: 'rtr',
                collector_number: '35',
                finish: 'normal',
                condition: 'LP',
                price: '32.00',
                in_stock_units: 2,
              },
              {
                sku_id: reportSkuId(
                  'e9be371c-c688-44ad-ab71-bd4c9f242d58',
                  'foil',
                  'NM',
                ),
                name: 'Force of Negation',
                set_code: 'mh1',
                collector_number: '52',
                finish: 'foil',
                condition: 'NM',
                price: '28.75',
                in_stock_units: 1,
              },
              {
                sku_id: reportSkuId(
                  '48caf4c4-745c-4072-bf3d-1a3fa7c3bc9c',
                  'etched',
                  'NM',
                ),
                name: 'Jeska, Thrice Reborn',
                set_code: 'cmr',
                collector_number: '186',
                finish: 'etched',
                condition: 'NM',
                price: '22.00',
                in_stock_units: 1,
              },
              {
                sku_id: reportSkuId(
                  'd6914dba-0d27-4055-ac34-b3ebf5802221',
                  'normal',
                  'NM',
                ),
                name: 'Rhystic Study',
                set_code: 'jmp',
                collector_number: '169',
                finish: 'normal',
                condition: 'NM',
                price: '18.50',
                in_stock_units: 2,
              },
            ],
            aging_bands: [
              { label: '0-30 days', in_stock_units: 22 },
              { label: '31-90 days', in_stock_units: 35 },
              { label: '91-180 days', in_stock_units: 25 },
              { label: '180+ days', in_stock_units: 12 },
            ],
          },
          {
            game: 'pokemon',
            unique_card_names: 2,
            totals: {
              inventory_value: '29.00',
              in_stock_units: 4,
              sku_count: 3,
              reserved_units: 1,
              sold_units: 0,
              revenue_to_date: '0.00',
              unpriced_units: 0,
            },
            top_sets: [
              {
                set_code: 'lost-origin',
                set_name: 'Lost Origin',
                in_stock_units: 3,
              },
              {
                set_code: 'sv-black-star-promos',
                set_name: 'SV Black Star Promos',
                in_stock_units: 1,
              },
            ],
            price_buckets: [
              { label: '$0.25-$0.50', in_stock_units: 0 },
              { label: '$0.50-$1', in_stock_units: 0 },
              { label: '$1-$2', in_stock_units: 0 },
              { label: '$2-$5', in_stock_units: 0 },
              { label: '$5-$10', in_stock_units: 4 },
              { label: '$10+', in_stock_units: 0 },
            ],
            top_hits: [
              {
                sku_id: reportSkuId('512036', 'holofoil', 'NM'),
                name: 'Charmander',
                set_code: 'sv-black-star-promos',
                collector_number: '044',
                finish: 'holofoil',
                condition: 'NM',
                price: '8.50',
                in_stock_units: 1,
              },
              {
                sku_id: reportSkuId('283917', 'reverse_holofoil', 'NM'),
                name: 'Abomasnow',
                set_code: 'lost-origin',
                collector_number: '043/196',
                finish: 'reverse_holofoil',
                condition: 'NM',
                price: '7.50',
                in_stock_units: 2,
              },
            ],
            aging_bands: [
              { label: '0-30 days', in_stock_units: 1 },
              { label: '31-90 days', in_stock_units: 1 },
              { label: '91-180 days', in_stock_units: 1 },
              { label: '180+ days', in_stock_units: 1 },
            ],
          },
          {
            game: 'pokemon_jp',
            unique_card_names: 1,
            totals: {
              inventory_value: '36.00',
              in_stock_units: 3,
              sku_count: 3,
              reserved_units: 1,
              sold_units: 0,
              revenue_to_date: '0.00',
              unpriced_units: 0,
            },
            top_sets: [
              {
                set_code: 'SV2a',
                set_name: 'Pokémon Card 151',
                in_stock_units: 3,
              },
            ],
            price_buckets: [
              { label: '$0.25-$0.50', in_stock_units: 0 },
              { label: '$0.50-$1', in_stock_units: 0 },
              { label: '$1-$2', in_stock_units: 0 },
              { label: '$2-$5', in_stock_units: 0 },
              { label: '$5-$10', in_stock_units: 1 },
              { label: '$10+', in_stock_units: 2 },
            ],
            top_hits: [
              {
                sku_id: reportSkuId('566838', 'holofoil', 'NM'),
                name: 'Snorlax (Master Ball Pattern)',
                set_code: 'SV2a',
                collector_number: '143/165',
                finish: 'holofoil',
                condition: 'NM',
                price: '25.00',
                in_stock_units: 1,
              },
            ],
            aging_bands: [
              { label: '0-30 days', in_stock_units: 3 },
              { label: '31-90 days', in_stock_units: 0 },
              { label: '91-180 days', in_stock_units: 0 },
              { label: '180+ days', in_stock_units: 0 },
            ],
          },
        ],
        revenue_by_month: [
          { month: '2026-03', revenue: '124.50', order_count: 8 },
          { month: '2026-04', revenue: '287.00', order_count: 15 },
          { month: '2026-05', revenue: '195.75', order_count: 12 },
          { month: '2026-06', revenue: '342.20', order_count: 18 },
          { month: '2026-07', revenue: '156.80', order_count: 9 },
          { month: '2026-08', revenue: '8.50', order_count: 1 },
        ],
        intake_vs_sales_by_week: [
          { week_start: '2026-06-01', added_units: 12, sold_units: 3 },
          { week_start: '2026-06-08', added_units: 8, sold_units: 5 },
          { week_start: '2026-06-15', added_units: 15, sold_units: 4 },
          { week_start: '2026-06-22', added_units: 6, sold_units: 7 },
          { week_start: '2026-06-29', added_units: 10, sold_units: 2 },
          { week_start: '2026-07-06', added_units: 14, sold_units: 6 },
          { week_start: '2026-07-13', added_units: 9, sold_units: 3 },
          { week_start: '2026-07-20', added_units: 11, sold_units: 4 },
          { week_start: '2026-07-27', added_units: 7, sold_units: 5 },
          { week_start: '2026-08-03', added_units: 18, sold_units: 1 },
          { week_start: '2026-08-10', added_units: 5, sold_units: 0 },
          { week_start: '2026-08-17', added_units: 3, sold_units: 0 },
        ],
      };
      return {
        generated_at: reportGeneratedAt,
        stale: reportStale,
        generation: reportGeneration,
        report,
      };
    },

    async createReport(): Promise<void> {
      reportGeneration = {
        status: 'queued',
        error: null,
        started_at: Math.floor(Date.now() / 1000),
        finished_at: null,
      };
      setTimeout(() => {
        reportGeneratedAt = Math.floor(Date.now() / 1000);
        reportStale = false;
        reportGeneration = {
          status: 'succeeded',
          error: null,
          started_at: reportGeneration!.started_at,
          finished_at: reportGeneratedAt,
        };
      }, 3000);
    },
  };
}
