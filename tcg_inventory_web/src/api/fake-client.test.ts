import { afterEach, describe, it, expect, vi } from 'vitest';
import { createFakeClient } from './fake-client';
import { createFakeScanUploader } from './fake-scan-uploader';
import type { ScanConfirmationRow } from './client';

async function findAllUnits(
  client: ReturnType<typeof createFakeClient>,
  skuId: string,
) {
  const units = [];
  let continuation: string | undefined;
  do {
    const page = await client.findUnits({
      sku_id: skuId,
      limit: 100,
      continuation,
    });
    units.push(...page.units);
    continuation = page.next_continuation ?? undefined;
  } while (continuation !== undefined);
  return units;
}

describe('createFakeClient', () => {
  it('returns registered games with ordered finishes, capabilities, and review regions', async () => {
    const client = createFakeClient();

    await expect(client.getGames()).resolves.toEqual({
      games: [
        {
          id: 'mtg',
          display_name: 'Magic: The Gathering',
          language: 'en',
          scanning_enabled: true,
          csv_import_enabled: true,
          sifting_enabled: true,
          default_finish_id: 'normal',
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
          scanning_enabled: true,
          csv_import_enabled: false,
          sifting_enabled: false,
          default_finish_id: 'normal',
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
          finishes: [
            { id: 'normal', display_name: 'Normal' },
            { id: 'holofoil', display_name: 'Holofoil' },
            { id: 'reverse_holofoil', display_name: 'Reverse Holofoil' },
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
          finishes: [
            { id: 'normal', display_name: 'Normal' },
            { id: 'holofoil', display_name: 'Holofoil' },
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
      ],
    });
  });

  it('searches Japanese Pokémon printings by the selected finish', async () => {
    const client = createFakeClient();

    const normals = await client.searchCards({
      game: 'pokemon_jp',
      query: 'Snorlax',
      finish: 'normal',
    });
    const holofoils = await client.searchCards({
      game: 'pokemon_jp',
      query: 'Snorlax',
      finish: 'holofoil',
    });

    expect(normals.cards.map((card) => card.external_id)).toEqual(['566488']);
    expect(holofoils.cards.map((card) => card.external_id)).toEqual([
      '566685',
      '566838',
    ]);
    expect(
      holofoils.cards.find((card) => card.external_id === '566838')?.name,
    ).toBe('Snorlax (Master Ball Pattern)');
  });

  it('returns exact catalog cards, paged alternatives, and search results', async () => {
    const client = createFakeClient();
    const firstCardResponse = await client.getCard({
      game: 'mtg',
      external_id: 'f29ba16f-c8fb-42fe-aabf-87089cb214a7',
    });
    const firstCard = firstCardResponse.card;

    expect(firstCard.name).toBe('Lightning Bolt');
    expect(firstCardResponse.fetchtcg_cards.normal).toEqual([
      {
        card_id: 'fake-mtg-f29ba16f-c8fb-42fe-aabf-87089cb214a7-normal',
        set_id: 'fake-mtg-Magic 2011',
      },
    ]);
    expect(firstCard).not.toHaveProperty('external_source');
    await expect(
      client.findCardAlternatives({
        game: 'mtg',
        external_id: firstCard.external_id,
        finish: 'normal',
        limit: 2,
      }),
    ).resolves.toMatchObject({
      cards: [firstCard, expect.objectContaining({ set_code: '2xm' })],
      next_continuation: 'fake:2',
    });
    await expect(
      client.findCardAlternatives({
        game: 'mtg',
        external_id: firstCard.external_id,
        finish: 'normal',
        limit: 2,
        continuation: 'fake:2',
      }),
    ).resolves.toMatchObject({
      cards: [expect.objectContaining({ set_code: 'sta' })],
      next_continuation: null,
    });

    const searchResults = await client.searchCards({
      game: 'mtg',
      query: 'Bolt',
      finish: 'normal',
      limit: 2,
    });
    expect(searchResults.cards.map((card) => card.set_code)).toEqual([
      'm11',
      '2xm',
    ]);
    expect(searchResults.next_continuation).toBe('fake:2');
    await expect(
      client.searchCards({
        game: 'mtg',
        query: 'Bolt',
        finish: 'normal',
        limit: 2,
        continuation: searchResults.next_continuation ?? undefined,
      }),
    ).resolves.toMatchObject({
      cards: [expect.objectContaining({ set_code: 'sta' })],
      next_continuation: null,
    });
    await expect(
      client.searchCards({
        game: 'mtg',
        query: 'Bolt',
        finish: 'normal',
      }),
    ).resolves.toMatchObject({
      cards: expect.arrayContaining([
        expect.objectContaining({ set_code: 'sta' }),
      ]),
      next_continuation: null,
    });
  });

  it('returns SKU images alongside inventory details', async () => {
    const client = createFakeClient();
    const response = await client.findSkus({ game: 'mtg', search: 'sol ring' });
    const nmSku = response.skus.find((sku) => sku.condition === 'NM');

    const { sku: detail, image_urls } = await client.getSku(nmSku!.sku_id);
    const units = await findAllUnits(client, detail.sku_id);

    expect(units.filter((unit) => unit.status === 'in_stock')).toHaveLength(6);
    expect(units.filter((unit) => unit.status === 'reserved')).toHaveLength(2);
    expect(image_urls.normal).toMatch(/^data:image\/svg\+xml/);
  });

  it('returns units ascending with derived locations', async () => {
    const client = createFakeClient();
    const solRingSkus = await client.findSkus({
      game: 'mtg',
      search: 'sol ring',
    });
    const skuId = solRingSkus.skus.find(
      (sku) => sku.condition === 'NM',
    )!.sku_id;

    const detail = (await client.getSku(skuId)).sku;
    const units = await findAllUnits(client, skuId);

    expect(detail.condition).toBe('NM');
    expect(units).toHaveLength(8);
    const sequenceNumbers = units.map((unit) => unit.sequence_number);
    expect(sequenceNumbers).toEqual([...sequenceNumbers].sort((a, b) => a - b));
    for (const unit of units) {
      const block = Math.floor(unit.sequence_number / 100);
      expect(unit.location).toBe(`A${block}-${unit.sequence_number % 100}`);
      expect(unit.created_at).toEqual(expect.any(Number));
      expect(unit.updated_at).toBeNull();
    }
    expect(units[0].status).toBe('reserved');
    expect(units[1].status).toBe('reserved');
  });

  it('paginates before filtering removed units and returns empty for unknown SKUs', async () => {
    const client = createFakeClient();
    const brainstorm = await client.findSkus({
      game: 'mtg',
      search: 'brainstorm',
    });
    const skuId = brainstorm.skus[0].sku_id;
    const firstPage = await client.findUnits({ sku_id: skuId, limit: 1 });
    await client.deleteUnit(skuId, firstPage.units[0].sequence_number);

    const removedPage = await client.findUnits({ sku_id: skuId, limit: 1 });
    expect(removedPage.units).toEqual([]);
    expect(removedPage.next_continuation).toBe('1');
    const nextPage = await client.findUnits({
      sku_id: skuId,
      limit: 1,
      continuation: removedPage.next_continuation!,
    });
    expect(nextPage.units).toHaveLength(1);

    await expect(
      client.findUnits({ sku_id: 'missing#normal#NM' }),
    ).resolves.toEqual({ units: [], next_continuation: null });
  });

  it('seeds a photographed Doubling Season unit', async () => {
    const client = createFakeClient();
    const doublingSeasonSkus = await client.findSkus({
      game: 'mtg',
      search: 'doubling season',
    });
    const skuId = doublingSeasonSkus.skus[0].sku_id;
    const units = await findAllUnits(client, skuId);

    expect(units).toHaveLength(1);
    expect(units[0].photos).toEqual(['fake-unit-photo-1']);
    const photos = await client.findPhotos({
      photo_ids: units[0].photos,
    });
    expect(photos.photos[0].url).toMatch(/^data:image\/svg\+xml,/);

    const solRingSkus = await client.findSkus({
      game: 'mtg',
      search: 'sol ring',
    });
    const solRingId = solRingSkus.skus.find(
      (sku) => sku.condition === 'NM',
    )!.sku_id;
    const solRing = await findAllUnits(client, solRingId);
    expect(solRing.every((unit) => unit.photos.length === 0)).toBe(true);
  });

  it('rejects unknown SKUs', async () => {
    const client = createFakeClient();

    await expect(client.getSku('missing#normal#NM')).rejects.toThrow(
      'Not Found',
    );
  });

  it('marks a unit removed on deleteUnit', async () => {
    const client = createFakeClient();
    const brainstormSkus = await client.findSkus({
      game: 'mtg',
      search: 'brainstorm',
    });
    const skuId = brainstormSkus.skus[0].sku_id;
    const units = await findAllUnits(client, skuId);
    const unit = units.find((entry) => entry.status === 'in_stock');

    await client.deleteUnit(skuId, unit!.sequence_number, 'damaged in storage');

    const updated = await findAllUnits(client, skuId);
    expect(updated.filter((entry) => entry.status === 'in_stock')).toHaveLength(
      units.filter((entry) => entry.status === 'in_stock').length - 1,
    );
    expect(
      updated.some((entry) => entry.sequence_number === unit!.sequence_number),
    ).toBe(false);
  });

  it('rejects deleteUnit for units that are not in stock', async () => {
    const client = createFakeClient();
    const manaCryptSkus = await client.findSkus({
      game: 'mtg',
      search: 'mana crypt',
    });
    const skuId = manaCryptSkus.skus[0].sku_id;
    const units = await findAllUnits(client, skuId);

    expect(units[0].status).toBe('reserved');
    await expect(
      client.deleteUnit(skuId, units[0].sequence_number),
    ).rejects.toThrow('unit is not in stock');
  });

  it('moves a unit to an existing SKU on updateUnit', async () => {
    const client = createFakeClient();
    const lightningBoltSkus = await client.findSkus({
      game: 'mtg',
      search: 'lightning bolt',
    });
    const sourceId = lightningBoltSkus.skus.find(
      (sku) => sku.condition === 'NM',
    )!.sku_id;
    const source = (await client.getSku(sourceId)).sku;
    const sourceUnits = await findAllUnits(client, sourceId);
    expect(source.condition).toBe('NM');
    const unit = sourceUnits.find((entry) => entry.status === 'in_stock');

    const response = await client.updateUnit(
      sourceId,
      unit!.sequence_number,
      'LP',
    );

    const targetId = lightningBoltSkus.skus.find(
      (sku) => sku.condition === 'LP',
    )!.sku_id;
    expect(response.sku_id).toBe(targetId);
    const target = (await client.getSku(targetId)).sku;
    const targetUnits = await findAllUnits(client, targetId);
    expect(target.condition).toBe('LP');
    expect(
      targetUnits.filter((entry) => entry.status === 'in_stock'),
    ).toHaveLength(3);
    expect(
      targetUnits.find(
        (entry) => entry.sequence_number === unit!.sequence_number,
      )?.status,
    ).toBe('in_stock');
    const movedUnit = targetUnits.find(
      (entry) => entry.sequence_number === unit!.sequence_number,
    )!;
    expect(movedUnit.created_at).toBe(unit!.created_at);
    expect(movedUnit.updated_at).toEqual(expect.any(Number));

    const updatedSource = await findAllUnits(client, sourceId);
    expect(
      updatedSource.filter((entry) => entry.status === 'in_stock'),
    ).toHaveLength(
      sourceUnits.filter((entry) => entry.status === 'in_stock').length - 1,
    );
  });

  it('creates the target SKU on updateUnit when it does not exist', async () => {
    const client = createFakeClient();
    const sylvanLibrarySkus = await client.findSkus({
      game: 'mtg',
      search: 'sylvan library',
    });
    const sourceId = sylvanLibrarySkus.skus[0].sku_id;
    const source = (await client.getSku(sourceId)).sku;
    const sourceUnits = await findAllUnits(client, sourceId);
    const unit = sourceUnits[0];

    const response = await client.updateUnit(
      sourceId,
      unit.sequence_number,
      'DMG',
    );

    expect(response.sku_id).not.toBe(source.sku_id);
    const target = (await client.getSku(response.sku_id)).sku;
    expect(target.game).toBe(source.game);
    expect(target).not.toHaveProperty('external_source');
    expect(target.external_id).toBe(source.external_id);
    expect(target.name).toBe('Sylvan Library');
    expect(target.condition).toBe('DMG');
    const targetUnits = await findAllUnits(client, response.sku_id);
    expect(
      targetUnits.filter((entry) => entry.status === 'in_stock'),
    ).toHaveLength(1);
    expect(targetUnits[0].sequence_number).toBe(unit.sequence_number);

    const browse = await client.findSkus({
      game: 'mtg',
      search: 'sylvan library',
    });
    expect(browse.skus).toHaveLength(2);
  });
});

describe('createFakeClient pokemon inventory', () => {
  it('seeds finish-specific product SKUs with independent game locations', async () => {
    const client = createFakeClient();

    const { games } = await client.getGames();
    expect(games.find((game) => game.id === 'pokemon')).toEqual({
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
      scan_confirmation_name_keywords: expect.arrayContaining(['cosmos holo']),
      scan_confirmation_set_keywords: expect.arrayContaining([
        'deck exclusives',
        'trainer kit',
        'starter set',
        'my first battle',
        'trading card game classic',
      ]),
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
    });

    const inventory = await client.findSkus({ game: 'pokemon' });
    const abomasnowSkus = inventory.skus.filter(
      (sku) => sku.name === 'Abomasnow',
    );
    expect(abomasnowSkus.map((sku) => sku.finish).sort()).toEqual([
      'normal',
      'reverse_holofoil',
    ]);
    expect(abomasnowSkus[0].sku_id).not.toBe(abomasnowSkus[1].sku_id);
    const normalAbomasnowSku = abomasnowSkus.find(
      (sku) => sku.finish === 'normal',
    );
    expect(normalAbomasnowSku).toBeDefined();
    const detail = (await client.getSku(normalAbomasnowSku!.sku_id)).sku;
    const detailUnits = await findAllUnits(client, detail.sku_id);
    expect(detail.external_id).toBe('283917');
    expect(detailUnits.map((unit) => unit.location)).toEqual(['A0-0', 'A0-1']);

    const magic = await client.findSkus({ game: 'mtg' });
    const magicDetail = (await client.getSku(magic.skus[0].sku_id)).sku;
    const magicUnits = await findAllUnits(client, magicDetail.sku_id);
    expect(magicUnits[0].sequence_number).toBe(0);
    expect(detailUnits[0].sequence_number).toBe(0);

    const japanese = await client.findSkus({ game: 'pokemon_jp' });
    expect(japanese.skus.map((sku) => sku.external_id).sort()).toEqual([
      '566488',
      '566685',
      '566838',
    ]);
    expect(
      japanese.skus.find((sku) => sku.external_id === '566838')?.price,
    ).toBe(25);
  });

  it('includes Pokémon stock and top hits in its report', async () => {
    const client = createFakeClient();

    const response = await client.getReport();

    expect(response.report.games.map((game) => game.game)).toEqual([
      'mtg',
      'pokemon',
      'pokemon_jp',
    ]);
    expect(response.report.totals).toMatchObject({
      inventory_value: '2959.35',
      in_stock_units: 101,
      sku_count: 47,
      reserved_units: 10,
    });
    const pokemon = response.report.games[1];
    expect(pokemon.totals).toMatchObject({
      inventory_value: '29.00',
      in_stock_units: 4,
      sku_count: 3,
    });
    expect(pokemon.top_hits[0]).toMatchObject({
      name: 'Charmander',
      finish: 'holofoil',
    });
    expect(response.report.games[2].totals).toMatchObject({
      inventory_value: '36.00',
      in_stock_units: 3,
      sku_count: 3,
      reserved_units: 1,
    });
    expect(response.report.games[2].top_hits[0]).toMatchObject({
      name: 'Snorlax (Master Ball Pattern)',
      finish: 'holofoil',
      price: '25.00',
    });
  });
});

const UPLOAD_BODY = 'opaque csv content';

describe('createFakeClient imports', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('seeds imports newest-first with an in-flight appraisal', async () => {
    const client = createFakeClient();

    const response = await client.findImports();

    expect(response.imports).toHaveLength(3);
    const [inFlight, review, confirmed] = response.imports;
    expect(inFlight.status).toBe('appraising');
    expect(inFlight.created_at).toBeGreaterThan(review.created_at);
    expect(review.status).toBe('review');
    expect(review.created_at).toBeGreaterThan(confirmed.created_at);
    expect(inFlight.row_count).toBeGreaterThan(0);
    expect(confirmed.status).toBe('confirmed');
    expect(inFlight).not.toHaveProperty('appraisal_error');
  });

  it('creates an import with canned demo rows without parsing uploaded csv', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();

    const created = await client.createImport(
      crypto.randomUUID(),
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );

    expect(created).toEqual({ import_id: expect.any(String) });

    const detail = await client.getImport(created.import_id);
    expect(detail.status).toBe('appraising');
    expect(detail.filename).toBe('bulk.csv');
    expect(detail.row_count).toBe(4);
    expect(detail.rows.map((row) => row.position)).toEqual([1, 2, 3, 4]);
    expect(detail.rows.map((row) => row.name)).toEqual([
      'Ponder',
      'Opt',
      'Opt',
      'Llanowar Elves',
    ]);
    expect(detail.rows[0].condition).toBe('MP');
    expect(detail.rows[1].condition).toBe('LP');
    expect(detail.rows[0].decision).toBeNull();
    expect(detail.rows[0].decision_reason).toBeNull();
  });

  it('progresses an uploaded import to review over time', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    const created = await client.createImport(
      crypto.randomUUID(),
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );

    vi.advanceTimersByTime(1000);
    let detail = await client.getImport(created.import_id);
    expect(detail.status).toBe('appraising');
    expect(detail.rows.filter((r) => r.decision !== null)).toHaveLength(2);

    vi.advanceTimersByTime(60_000);
    detail = await client.getImport(created.import_id);
    expect(detail.status).toBe('review');
    expect(detail.rows.filter((r) => r.decision === 'keep')).toHaveLength(3);
    expect(detail.rows.filter((r) => r.decision === 'review')).toHaveLength(1);
    expect(detail.rows[0].decision).toBe('review');
    expect(detail.rows[0].decision_reason).toBe('non-English card');
    expect(detail.rows[3].decision).toBe('keep');

    const list = await client.findImports();
    expect(list.imports[0].import_id).toBe(created.import_id);
    expect(list.imports[0].status).toBe('review');
  });

  it('updates a review condition without changing appraisal values', async () => {
    const client = createFakeClient();
    const review = (await client.findImports()).imports.find(
      (item) => item.status === 'review',
    );
    const before = await client.getImport(review!.import_id);
    const row = before.rows.find((item) => item.decision === 'keep')!;

    await expect(
      client.updateImportRow(review!.import_id, row.position, 'LP'),
    ).resolves.toBeUndefined();

    const after = await client.getImport(review!.import_id);
    const updated = after.rows.find((item) => item.position === row.position)!;
    expect(updated.condition).toBe('LP');
    expect(updated.decision).toBe(row.decision);
    expect(updated.market_price).toBe(row.market_price);
    expect(updated.suggested_price).toBe(row.suggested_price);
  });

  it('completes the seeded in-flight appraisal over time', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();

    vi.advanceTimersByTime(60_000);

    const response = await client.findImports();
    expect(response.imports[0].status).toBe('review');
  });

  it('returns the same import when an upload operation is retried', async () => {
    const client = createFakeClient();

    const created = await client.createImport(
      'upload-1',
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );
    const retried = await client.createImport(
      'upload-1',
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );
    const next = await client.createImport(
      'upload-2',
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );

    expect(retried).toEqual(created);
    expect(next.import_id).not.toBe(created.import_id);
  });

  it('accepts invalid csv content in fake mode', async () => {
    const client = createFakeClient();

    const created = await client.createImport(
      crypto.randomUUID(),
      'mtg',
      'bad.csv',
      'Name,Quantity\nOpt,1',
    );

    expect((await client.getImport(created.import_id)).row_count).toBe(4);
  });

  it('rejects unknown import ids', async () => {
    const client = createFakeClient();

    await expect(client.getImport('missing')).rejects.toThrow('Not Found');
  });

  it('appraises prices for keep and discard rows', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();

    vi.advanceTimersByTime(60_000);
    const detail = await client.getImport('fake-import-2');
    const keepRow = detail.rows.find((row) => row.decision === 'keep');
    const discardRow = detail.rows.find((row) => row.decision === 'discard');
    expect(keepRow?.market_price).toMatch(/^\d+\.\d{2}$/);
    expect(keepRow?.suggested_price).toMatch(/^\d+\.\d{2}$/);
    expect(Number(discardRow?.market_price)).toBeLessThan(0.25);
    expect(discardRow?.suggested_price).toBeNull();
  });

  it('rejects confirm unless the import is in review', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    const created = await client.createImport(
      crypto.randomUUID(),
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );

    await expect(client.confirmImport(created.import_id)).rejects.toThrow(
      'import is not in review status',
    );

    vi.advanceTimersByTime(60_000);
    await client.confirmImport(created.import_id);
    await expect(
      client.confirmImport(created.import_id),
    ).resolves.toBeUndefined();
    expect((await client.getImport(created.import_id)).status).toBe(
      'confirming',
    );
    expect((await client.getImport(created.import_id)).status).toBe(
      'confirmed',
    );
    await expect(
      client.confirmImport(created.import_id),
    ).resolves.toBeUndefined();
  });

  it('confirms keep rows asynchronously into inventory and skips review rows', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    const created = await client.createImport(
      crypto.randomUUID(),
      'mtg',
      'bulk.csv',
      UPLOAD_BODY,
    );
    vi.advanceTimersByTime(60_000);

    await expect(
      client.confirmImport(created.import_id),
    ).resolves.toBeUndefined();
    const confirming = await client.getImport(created.import_id);
    expect(confirming.status).toBe('confirming');
    expect(confirming.placement_instructions).toBeNull();

    const detail = await client.getImport(created.import_id);
    expect(detail.status).toBe('confirmed');
    expect(detail.unit_count).toBe(3);
    expect(detail.total_suggested_price).toBe('9.00');
    expect(detail.placement_instructions).toEqual([
      {
        block: 'A6',
        from_location: 'A6-0',
        to_location: 'A6-2',
        from_name: 'Llanowar Elves',
        to_name: 'Opt',
        unit_count: 3,
      },
    ]);

    // the stack bottom (llanowar elves) gets the first sequence number
    const elvesCandidates = await client.findSkus({
      game: 'mtg',
      search: 'llanowar elves',
    });
    const elvesDetails = await Promise.all(
      elvesCandidates.skus.map(
        async (sku) => (await client.getSku(sku.sku_id)).sku,
      ),
    );
    const elves = elvesDetails.find(
      (sku) => sku.external_id === '581b7327-3215-4a4f-b4ae-d9d4002ba882',
    )!;
    const elvesUnits = await findAllUnits(client, elves.sku_id);
    expect(
      elvesUnits.filter((unit) => unit.status === 'in_stock'),
    ).toHaveLength(7);
    expect(elvesUnits.map((unit) => unit.sequence_number)).toContain(600);

    // the lp opt sku did not exist and is created by the confirm
    const optCandidates = await client.findSkus({ game: 'mtg', search: 'opt' });
    const optDetails = await Promise.all(
      optCandidates.skus.map(
        async (sku) => (await client.getSku(sku.sku_id)).sku,
      ),
    );
    const opt = optDetails.find(
      (sku) =>
        sku.external_id === '25f2e4d0-effd-4e83-b7aa-1a0d8f120951' &&
        sku.condition === 'LP',
    )!;
    const optUnits = await findAllUnits(client, opt.sku_id);
    expect(optUnits.filter((unit) => unit.status === 'in_stock')).toHaveLength(
      2,
    );
    expect(optUnits.map((unit) => unit.sequence_number)).toEqual([601, 602]);

    // the review row never becomes a unit
    const ponderCandidates = await client.findSkus({
      game: 'mtg',
      search: 'ponder',
    });
    const ponderDetails = await Promise.all(
      ponderCandidates.skus.map(
        async (sku) => (await client.getSku(sku.sku_id)).sku,
      ),
    );
    expect(
      ponderDetails.some(
        (sku) =>
          sku.external_id === '81c908ee-e70a-4406-a32d-ab5ab17e67b1' &&
          sku.finish === 'normal' &&
          sku.condition === 'MP',
      ),
    ).toBe(false);

    const refreshedDetail = await client.getImport(created.import_id);
    expect(refreshedDetail.status).toBe('confirmed');
    expect(refreshedDetail.total_suggested_price).toBe('9.00');
  });

  it('splits placement instructions at block boundaries', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    let detail: Awaited<ReturnType<typeof client.getImport>> | null = null;
    for (let importNumber = 0; importNumber < 34; importNumber += 1) {
      const created = await client.createImport(
        crypto.randomUUID(),
        'mtg',
        `batch-${importNumber}.csv`,
        UPLOAD_BODY,
      );
      vi.advanceTimersByTime(60_000);
      await client.confirmImport(created.import_id);
      await client.getImport(created.import_id);
      detail = await client.getImport(created.import_id);
    }

    expect(detail?.unit_count).toBe(3);
    expect(detail?.placement_instructions?.map(({ block }) => block)).toEqual([
      'A6',
      'A7',
    ]);
    expect(
      detail?.placement_instructions?.map(({ unit_count }) => unit_count),
    ).toEqual([1, 2]);
  });

  it('confirms an import with no keep rows without placements', async () => {
    const client = createFakeClient();
    const importId = 'fake-import-3';
    const detail = await client.getImport(importId);
    for (const row of detail.rows) {
      await client.deleteImportRow(importId, row.position);
    }

    await client.confirmImport(importId);
    await client.getImport(importId);
    const confirmed = await client.getImport(importId);

    expect(confirmed.unit_count).toBe(0);
    expect(confirmed.total_suggested_price).toBe('0.00');
    expect(confirmed.placement_instructions).toEqual([]);
  });
});

describe('createFakeClient sifts', () => {
  it('seeds mixed and all-below-threshold sifts newest-first', async () => {
    const client = createFakeClient();

    const page = await client.findSifts({ limit: 1 });
    expect(page.sifts).toHaveLength(1);
    expect(page.sifts[0]).toMatchObject({
      sift_id: 'fake-sift-2',
      price_threshold: '0.25',
      price_currency: 'USD',
      row_count: 30,
    });
    expect(page.next_continuation).toBe('1');

    const nextPage = await client.findSifts({
      limit: 1,
      continuation: page.next_continuation!,
    });
    expect(nextPage.sifts[0].sift_id).toBe('fake-sift-1');
    expect(nextPage.next_continuation).toBeNull();

    const mixed = await client.getSift(page.sifts[0].sift_id);
    expect(mixed.rows.map((row) => row.position)).toEqual(
      Array.from({ length: 30 }, (_, index) => index + 1),
    );
    expect(mixed.rows.slice(1, 4).map((row) => row.purchase_price)).toEqual([
      '0.25',
      '0.55',
      '2.10',
    ]);
    expect(mixed.rows[5].purchase_price).toBeNull();
    expect(mixed.rows[6].purchase_price).toBe('0.08');
    expect(mixed.rows[0].image_urls.normal).toContain('data:image/svg+xml');

    const allBelow = await client.getSift(nextPage.sifts[0].sift_id);
    expect(allBelow.rows.map((row) => row.purchase_price)).toEqual([
      '0.01',
      '0.10',
      null,
    ]);
  });

  it('creates and immediately returns all rows for an uploaded sift', async () => {
    const client = createFakeClient();

    const created = await client.createSift(
      'upload-1',
      'mtg',
      'bulk.csv',
      'opaque csv body',
      '0.30',
    );
    const detail = await client.getSift(created.sift_id);

    expect(detail).toMatchObject({
      sift_id: created.sift_id,
      game: 'mtg',
      filename: 'bulk.csv',
      row_count: 30,
      price_threshold: '0.30',
      price_currency: 'USD',
    });
    expect(detail.rows).toHaveLength(30);
    expect(detail.rows[0].purchase_price).toBe('0.11');
    expect(detail.rows[1].purchase_price).toBe('0.25');
    expect(detail.rows[5].purchase_price).toBeNull();
  });

  it('returns the same sift when a creation operation is retried', async () => {
    const client = createFakeClient();

    const created = await client.createSift(
      'upload-1',
      'mtg',
      'bulk.csv',
      'csv body',
      '0.25',
    );
    const retried = await client.createSift(
      'upload-1',
      'mtg',
      'other.csv',
      'different csv',
      '0.50',
    );
    const next = await client.createSift(
      'upload-2',
      'mtg',
      null,
      'csv body',
      '0.25',
    );

    expect(retried).toEqual(created);
    expect(next.sift_id).not.toBe(created.sift_id);
    expect((await client.findSifts()).sifts[0].sift_id).toBe(next.sift_id);
  });

  it('returns copied detail rows and rejects unsupported games and unknown IDs', async () => {
    const client = createFakeClient();
    const detail = await client.getSift('fake-sift-2');
    detail.rows[0].name = 'Changed by caller';

    expect((await client.getSift('fake-sift-2')).rows[0].name).toBe('Ponder');
    await expect(
      client.createSift('upload-pokemon', 'pokemon', null, 'csv', '0.25'),
    ).rejects.toThrow('Sifting is unavailable for game: pokemon');
    await expect(client.getSift('missing')).rejects.toThrow('Not Found');
  });
});

describe('createFakeClient scans', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('seeds scan jobs in newest-first order', async () => {
    const client = createFakeClient();

    const firstPage = await client.findScans();

    expect(firstPage.scans.map((scan) => scan.scan_id)).toEqual([
      'fake-scan-uploading',
      'fake-scan-identifying',
      'fake-scan-reviewing',
      'fake-scan-confirmed',
    ]);
    expect(firstPage.scans.map((scan) => scan.status)).toEqual([
      'uploading',
      'identifying',
      'reviewing',
      'confirmed',
    ]);
    expect(firstPage.next_continuation).toBeNull();
    expect(firstPage.scans[3].import_id).toBe('fake-import-1');
  });

  it('creates lexical upload slots and returns defensive scan details', async () => {
    const client = createFakeClient();

    const created = await client.createScan({
      game: 'mtg',
      condition: 'LP',
      finish: 'foil',
      files: [
        { filename: '10.jpg', size_bytes: 200 },
        { filename: '2.jpg', size_bytes: 100 },
      ],
    });

    expect(created.scan_id).toMatch(/^fake-scan-/);
    expect(created.rows.map((row) => row.filename)).toEqual([
      '10.jpg',
      '2.jpg',
    ]);
    expect(created.rows.every((row) => !row.uploaded)).toBe(true);
    expect(created.rows[0].upload_headers).toEqual({
      'Content-Type': 'image/jpeg',
    });

    created.rows[0].filename = 'mutated.jpg';
    const reread = await client.getScan(created.scan_id);
    expect(reread.rows[0].filename).toBe('10.jpg');
  });

  it('rejects identification until every upload slot is complete', async () => {
    const client = createFakeClient();

    await expect(client.identifyScan('fake-scan-uploading')).rejects.toThrow(
      'all scan files must be uploaded',
    );
  });

  it('assumes a created batch uploads successfully on verification', async () => {
    const client = createFakeClient();
    const uploader = createFakeScanUploader();
    const created = await client.createScan({
      game: 'mtg',
      condition: 'LP',
      finish: 'foil',
      files: [
        { filename: '001.jpg', size_bytes: 3 },
        { filename: '002.jpg', size_bytes: 4 },
      ],
    });
    await uploader.uploadBatch(
      created.scan_id,
      created.rows.map((slot) => ({
        slot,
        file: new File(['x'.repeat(slot.size_bytes)], slot.filename, {
          type: 'image/jpeg',
        }),
      })),
    );

    expect(
      (await client.getScan(created.scan_id)).rows.every((row) => row.uploaded),
    ).toBe(true);
    await expect(client.identifyScan(created.scan_id)).resolves.toBeUndefined();
    await expect(client.identifyScan(created.scan_id)).resolves.toBeUndefined();
    expect((await client.getScan(created.scan_id)).status).toBe('identifying');
  });

  it.each([
    ['normal', '226395', 'SWSH04', '025/185'],
    ['reverse_holofoil', '226395', 'SWSH04', '025/185'],
    ['holofoil', '124026', 'EVO', '11/108'],
  ] as const)(
    'identifies and confirms a Pokémon %s scan into its matching import',
    async (finish, externalId, setCode, collectorNumber) => {
      vi.useFakeTimers();
      const client = createFakeClient();
      const created = await client.createScan({
        game: 'pokemon',
        condition: 'NM',
        finish,
        files: [{ filename: '001.jpg', size_bytes: 100 }],
      });

      await client.identifyScan(created.scan_id);
      vi.advanceTimersByTime(1_000);
      const identified = await client.getScan(created.scan_id);
      expect(identified.status).toBe('reviewing');
      expect(identified.rows[0].suggestions).toEqual([
        expect.objectContaining({
          card: expect.objectContaining({
            external_id: externalId,
            name: 'Charizard',
          }),
        }),
      ]);

      await client.confirmScan(created.scan_id, {
        rows: [{ scan_position: 1, external_id: externalId }],
      });
      const confirmed = await client.getScan(created.scan_id);
      const imported = await client.getImport(confirmed.import_id!);

      expect(imported.game).toBe('pokemon');
      expect(imported.rows).toMatchObject([
        {
          external_id: externalId,
          name: 'Charizard',
          set_code: setCode,
          collector_number: collectorNumber,
          finish,
        },
      ]);
    },
  );

  it.each([
    ['normal', '566488', 'SV2a', '143/165'],
    ['holofoil', '566685', 'SV2a', '143/165'],
  ] as const)(
    'identifies and confirms a Japanese Pokémon %s scan',
    async (finish, externalId, setCode, collectorNumber) => {
      vi.useFakeTimers();
      const client = createFakeClient();
      const created = await client.createScan({
        game: 'pokemon_jp',
        condition: 'NM',
        finish,
        files: [{ filename: '001.jpg', size_bytes: 100 }],
      });

      await client.identifyScan(created.scan_id);
      vi.advanceTimersByTime(1_000);
      const identified = await client.getScan(created.scan_id);
      expect(identified.rows[0].suggestions[0].card).toMatchObject({
        external_id: externalId,
      });

      await client.confirmScan(created.scan_id, {
        rows: [{ scan_position: 1, external_id: externalId }],
      });
      const confirmed = await client.getScan(created.scan_id);
      const imported = await client.getImport(confirmed.import_id!);

      expect(imported.game).toBe('pokemon_jp');
      expect(imported.rows).toMatchObject([
        {
          external_id: externalId,
          set_code: setCode,
          collector_number: collectorNumber,
          finish,
        },
      ]);
    },
  );

  it.each([
    ['normal', 'pkcn_151c-001:151_C_standard_normal'],
    ['holofoil', 'pkcn_151c-001:151_C_MBP_foil'],
  ] as const)(
    'identifies and confirms a Chinese Pokémon %s scan',
    async (finish, externalId) => {
      // arrange
      vi.useFakeTimers();
      const client = createFakeClient();
      const created = await client.createScan({
        game: 'pokemon_cn',
        condition: 'NM',
        finish,
        files: [{ filename: '001.jpg', size_bytes: 100 }],
      });

      // act
      await client.identifyScan(created.scan_id);
      vi.advanceTimersByTime(1_000);
      const identified = await client.getScan(created.scan_id);
      await client.confirmScan(created.scan_id, {
        rows: [{ scan_position: 1, external_id: externalId }],
      });
      const confirmed = await client.getScan(created.scan_id);
      const imported = await client.getImport(confirmed.import_id!);

      // assert
      expect(identified.status).toBe('reviewing');
      expect(identified.rows[0].suggestions).toEqual([
        expect.objectContaining({
          card: expect.objectContaining({
            external_id: externalId,
            name: 'Bulbasaur',
          }),
        }),
      ]);
      expect(imported.game).toBe('pokemon_cn');
      expect(imported.rows).toMatchObject([
        {
          external_id: externalId,
          name: 'Bulbasaur',
          collector_number: '001/151',
          finish,
        },
      ]);
    },
  );

  it('lets a Japanese scan manually select the photo-gated Master Ball printing', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    const created = await client.createScan({
      game: 'pokemon_jp',
      condition: 'NM',
      finish: 'holofoil',
      files: [{ filename: '001.jpg', size_bytes: 100 }],
    });

    await client.identifyScan(created.scan_id);
    vi.advanceTimersByTime(1_000);
    await client.getScan(created.scan_id);
    await client.confirmScan(created.scan_id, {
      rows: [{ scan_position: 1, external_id: '566838' }],
    });
    const confirmed = await client.getScan(created.scan_id);
    vi.advanceTimersByTime(1_000);
    const imported = await client.getImport(confirmed.import_id!);

    expect(imported.rows[0]).toMatchObject({
      external_id: '566838',
      name: 'Snorlax (Master Ball Pattern)',
      finish: 'holofoil',
      market_price: '30.00',
      suggested_price: '25.00',
      needs_photos: true,
    });
    await expect(client.confirmImport(imported.import_id)).rejects.toThrow(
      '1 rows need photos before confirm',
    );
    await client.addRowPhoto(
      imported.import_id,
      imported.rows[0].position,
      new Blob([new Uint8Array([0xff, 0xd8, 0xff])], { type: 'image/jpeg' }),
    );
    expect(
      (await client.getImport(imported.import_id)).rows[0].needs_photos,
    ).toBe(false);
    await client.confirmImport(imported.import_id);
    await client.getImport(imported.import_id);
    expect((await client.getImport(imported.import_id)).status).toBe(
      'confirmed',
    );
  });

  it('confirms a reviewing scan once and creates rows in scan order', async () => {
    const client = createFakeClient();
    await client.deleteScanRow('fake-scan-reviewing', 2);
    const rows: ScanConfirmationRow[] = [
      {
        scan_position: 3,
        external_id: '4f616706-ec97-4923-bb1e-11a69fbaa1f8',
      },
      {
        scan_position: 1,
        external_id: 'f29ba16f-c8fb-42fe-aabf-87089cb214a8',
      },
    ];

    await expect(
      client.confirmScan('fake-scan-reviewing', { rows }),
    ).resolves.toBeUndefined();
    await expect(
      client.confirmScan('fake-scan-reviewing', { rows }),
    ).resolves.toBeUndefined();
    const confirmedScan = await client.getScan('fake-scan-reviewing');
    await expect(
      client.confirmScan('fake-scan-reviewing', { rows }),
    ).resolves.toBeUndefined();
    const repeatedScan = await client.getScan('fake-scan-reviewing');
    const imported = await client.getImport(confirmedScan.import_id!);

    expect(confirmedScan.status).toBe('confirmed');
    expect(confirmedScan.row_count).toBe(3);
    expect(confirmedScan.rows.map((row) => row.scan_position)).toEqual([1, 3]);
    expect(repeatedScan.import_id).toBe(confirmedScan.import_id);
    expect(imported.rows).toMatchObject([
      {
        position: 1,
        name: 'Lightning Bolt',
        set_code: '2xm',
        set_name: 'Double Masters',
        collector_number: '132',
        finish: 'etched',
        condition: 'MP',
        external_id: 'f29ba16f-c8fb-42fe-aabf-87089cb214a8',
      },
      {
        position: 2,
        name: 'Counterspell',
        set_code: 'mh2',
        set_name: 'Modern Horizons 2',
        collector_number: '267',
        finish: 'etched',
        condition: 'MP',
        external_id: '4f616706-ec97-4923-bb1e-11a69fbaa1f8',
      },
    ]);
  });

  it('fails fake confirmation for missing or finish-ineligible printings', async () => {
    for (const externalId of [
      'missing',
      '323db259-d35e-467d-9a46-4adcb2fc107c',
    ]) {
      const client = createFakeClient();
      await client.confirmScan('fake-scan-reviewing', {
        rows: [
          { scan_position: 1, external_id: externalId },
          { scan_position: 2, external_id: externalId },
          { scan_position: 3, external_id: externalId },
        ],
      });

      await expect(client.getScan('fake-scan-reviewing')).rejects.toThrow(
        externalId === 'missing'
          ? 'catalog printing not found'
          : 'catalog printing does not support finish etched',
      );
    }
  });

  it('keeps scan positions stable when a reviewing row is deleted', async () => {
    const client = createFakeClient();

    await client.deleteScanRow('fake-scan-reviewing', 2);
    const scan = await client.getScan('fake-scan-reviewing');

    expect(scan.rows.map((row) => row.scan_position)).toEqual([1, 3]);
    expect(scan.row_count).toBe(3);
  });

  it('deletes only reviewing scans', async () => {
    const client = createFakeClient();
    await client.deleteScan('fake-scan-reviewing');
    await expect(client.getScan('fake-scan-reviewing')).rejects.toThrow(
      'Not Found',
    );

    for (const scanId of [
      'fake-scan-uploading',
      'fake-scan-identifying',
      'fake-scan-confirmed',
    ]) {
      await expect(client.deleteScan(scanId)).rejects.toThrow(
        'scan is not in a deletable status',
      );
    }
  });
});

describe('createFakeClient row photos', () => {
  const jpeg = () =>
    new Blob([new Uint8Array([0xff, 0xd8, 0xff])], { type: 'image/jpeg' });

  it('seeds a keep row at NZ$20+ with needs_photos', async () => {
    const client = createFakeClient();

    const detail = await client.getImport('fake-import-3');

    expect(detail.status).toBe('review');
    expect(detail.total_suggested_price).toBe('60.25');
    const flagged = detail.rows.find((row) => row.needs_photos);
    expect(flagged).toMatchObject({
      position: 1,
      name: 'Doubling Season',
      decision: 'keep',
      suggested_price: '60.00',
      photos: [],
      needs_photos: true,
    });
    expect(detail.rows.find((row) => row.position === 2)?.needs_photos).toBe(
      false,
    );
    expect(detail.rows.find((row) => row.position === 3)?.needs_photos).toBe(
      false,
    );
  });

  it('appends object-url photos in upload order and clears needs_photos', async () => {
    const client = createFakeClient();

    await client.addRowPhoto('fake-import-3', 1, jpeg());
    await client.addRowPhoto('fake-import-3', 1, jpeg());
    const detail = await client.getImport('fake-import-3');
    const row = detail.rows[0];

    expect(row.photos).toHaveLength(2);
    expect(row.photos).toEqual(['fake-photo-1', 'fake-photo-2']);
    const photos = await client.findPhotos({ photo_ids: row.photos });
    expect(photos.photos[0].url).toMatch(/^blob:/);
    expect(photos.photos[1].url).toMatch(/^blob:/);
    expect(photos.photos[0].url).not.toBe(photos.photos[1].url);
    expect(row.needs_photos).toBe(false);
  });

  it('promotes the next photo when the first is deleted', async () => {
    const client = createFakeClient();
    await client.addRowPhoto('fake-import-3', 1, jpeg());
    await client.addRowPhoto('fake-import-3', 1, jpeg());
    const before = (await client.getImport('fake-import-3')).rows[0];

    await client.deleteRowPhoto('fake-import-3', 1, before.photos[0]);
    const after = (await client.getImport('fake-import-3')).rows[0];

    expect(after.photos).toEqual([before.photos[1]]);
    expect(after.needs_photos).toBe(false);
  });

  it('sets needs_photos again when the last photo is removed', async () => {
    const client = createFakeClient();
    await client.addRowPhoto('fake-import-3', 1, jpeg());
    const photoId = (await client.getImport('fake-import-3')).rows[0].photos[0];

    await client.deleteRowPhoto('fake-import-3', 1, photoId);

    expect((await client.getImport('fake-import-3')).rows[0].needs_photos).toBe(
      true,
    );
  });

  it('rejects a sixth photo', async () => {
    const client = createFakeClient();
    for (let i = 0; i < 5; i += 1) {
      await client.addRowPhoto('fake-import-3', 1, jpeg());
    }

    await expect(
      client.addRowPhoto('fake-import-3', 1, jpeg()),
    ).rejects.toThrow('a row may have at most 5 photos');
  });

  it('rejects photos on non-keep rows', async () => {
    const client = createFakeClient();

    await expect(
      client.addRowPhoto('fake-import-3', 3, jpeg()),
    ).rejects.toThrow('photos can only be created on keep rows');
  });

  it('rejects photo mutations unless the import is in review', async () => {
    const client = createFakeClient();

    await expect(
      client.addRowPhoto('fake-import-1', 1, jpeg()),
    ).rejects.toThrow('import is not in review status');
    await expect(
      client.deleteRowPhoto('fake-import-1', 1, 'fake-photo-1'),
    ).rejects.toThrow('import is not in review status');
  });

  it('rejects unknown photo ids', async () => {
    const client = createFakeClient();

    await expect(
      client.deleteRowPhoto('fake-import-3', 1, 'missing'),
    ).rejects.toThrow('Not Found');
  });
});

describe('createFakeClient orders', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('seeds orders newest-first covering every state', async () => {
    const client = createFakeClient();

    const response = await client.findOrders();

    expect(response.orders.map((order) => order.state)).toEqual([
      'awaiting_payment',
      'to_pick',
      'fulfilled',
      'voided',
    ]);
    const acceptedAts = response.orders.map((order) => order.accepted_at);
    expect(acceptedAts).toEqual([...acceptedAts].sort((a, b) => b - a));
    const toPick = response.orders[1];
    expect(toPick.order_id).toBe('83647');
    expect(toPick.unit_count).toBe(5);
    expect(toPick.total_price).toBe('30.90');
    expect(toPick.items_total_price).toBe('30.90');
    expect(toPick.listed_total_price).toBe('31.00');
    expect(toPick.delivery_mode).toBe('PICKUP');
    expect(response.orders[0].items_total_price).toBe('479.90');
    expect(response.orders[0].listed_total_price).toBe('431.50');
    expect(response.orders[2].items_total_price).toBe('8.50');
    expect(response.orders[2].listed_total_price).toBe('8.50');
    expect(response.orders[3].items_total_price).toBe('4.20');
    expect(response.orders[3].listed_total_price).toBeNull();
  });

  it('returns order units ascending with derived locations', async () => {
    const client = createFakeClient();

    const detail = await client.getOrder('83647');

    expect(detail.state).toBe('to_pick');
    expect(detail.units).toHaveLength(5);
    expect(detail.units.map((unit) => unit.game)).toEqual([
      'mtg',
      'mtg',
      'mtg',
      'pokemon',
      'pokemon_jp',
    ]);
    for (const unit of detail.units) {
      const block = Math.floor(unit.sequence_number / 100);
      expect(unit.location).toBe(`A${block}-${unit.sequence_number % 100}`);
      expect(unit).not.toHaveProperty('external_source');
      expect(unit.image_urls.small).toMatch(/^data:image\/svg\+xml/);
      expect(unit.image_urls.normal).toMatch(/^data:image\/svg\+xml/);
      expect(unit.external_id).toBeTruthy();
      if (unit.game === 'mtg') {
        expect(unit.external_id).toMatch(/^[0-9a-f-]{36}$/);
      } else if (unit.game === 'pokemon') {
        expect(unit.external_id).toBe('283917');
      } else {
        expect(unit.external_id).toBe('566685');
      }
    }
    for (const unit of detail.units) {
      expect(unit.current_location).toMatch(/^A\d+-\d+$/);
      // gaps only ever pull a card forward from its insertion offset
      const currentOffset = Number(unit.current_location!.split('-')[1]);
      expect(currentOffset).toBeLessThanOrEqual(unit.sequence_number % 100);
    }
    const neighbors = detail.units.flatMap((unit) =>
      [unit.previous_card, unit.next_card].filter((card) => card != null),
    );
    expect(neighbors.length).toBeGreaterThan(0);
    for (const card of neighbors) {
      expect(card.name).toBeTruthy();
      expect(card.set_code).toBeTruthy();
      expect(card.collector_number).toBeTruthy();
    }
    const solRingUnits = detail.units.filter(
      (unit) => unit.name === 'Sol Ring',
    );
    expect(solRingUnits).toHaveLength(2);
    // the 8.00 line total splits evenly across its two units
    expect(solRingUnits.every((unit) => unit.price === '4.00')).toBe(true);
    const aberration = detail.units.find(
      (unit) => unit.name === 'Elvish Aberration',
    );
    expect(aberration?.set_code).toBe('a25');
    expect(aberration?.collector_number).toBe('167');
    expect(aberration?.finish).toBe('normal');
    expect(aberration?.condition).toBe('NM');
    expect(aberration?.price).toBe('2.90');
    const abomasnow = detail.units.find((unit) => unit.game === 'pokemon');
    expect(abomasnow?.name).toBe('Abomasnow');
    expect(abomasnow?.external_id).toBe('283917');
    expect(abomasnow?.current_location).toBe('A0-0');
    expect(abomasnow?.next_card?.name).toBe('Abomasnow');
    expect(detail.lines).toEqual([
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
        finish: 'normal',
        condition: 'NM',
        quantity: 1,
        price: '2.90',
        listed_price: '3.00',
      },
      {
        game: 'pokemon',
        name: 'Abomasnow',
        set_code: 'lost-origin',
        set_name: 'Lost Origin',
        collector_number: '043/196',
        finish: 'normal',
        condition: 'NM',
        quantity: 1,
        price: '8.00',
        listed_price: '7.00',
      },
      {
        game: 'pokemon_jp',
        name: 'Snorlax (Poké Ball Pattern)',
        set_code: 'SV2a',
        set_name: 'Pokémon Card 151',
        collector_number: '143/165',
        finish: 'holofoil',
        condition: 'NM',
        quantity: 1,
        price: '12.00',
        listed_price: '11.00',
      },
    ]);
  });

  it('rejects unknown order ids', async () => {
    const client = createFakeClient();

    await expect(client.getOrder('missing')).rejects.toThrow('Not Found');
  });

  it('starts fulfillment and marks units sold asynchronously on confirmOrder', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();

    await expect(client.confirmOrder('83647')).resolves.toBeUndefined();

    const fulfilling = await client.getOrder('83647');
    expect(fulfilling.state).toBe('fulfilling');
    expect(fulfilling.units).toHaveLength(5);

    await vi.advanceTimersByTimeAsync(500);
    const detail = await client.getOrder('83647');
    expect(detail.state).toBe('fulfilled');

    const solRingSkus = await client.findSkus({
      game: 'mtg',
      search: 'sol ring',
    });
    const solRingSummary = solRingSkus.skus.find(
      (sku) => sku.condition === 'NM',
    )!;
    const solRing = await findAllUnits(client, solRingSummary.sku_id);
    expect(solRing.filter((unit) => unit.status === 'reserved')).toHaveLength(
      0,
    );
    expect(solRing.filter((unit) => unit.status === 'sold')).toHaveLength(2);
    expect(solRing.filter((unit) => unit.status === 'in_stock')).toHaveLength(
      6,
    );

    const aberrationSkus = await client.findSkus({
      game: 'mtg',
      search: 'elvish aberration',
    });
    const aberrationSummary = aberrationSkus.skus.find(
      (sku) => sku.condition === 'NM',
    )!;
    const aberration = await findAllUnits(client, aberrationSummary.sku_id);
    expect(
      aberration.filter((unit) => unit.status === 'reserved'),
    ).toHaveLength(0);
    expect(aberration.filter((unit) => unit.status === 'sold')).toHaveLength(1);

    const list = await client.findOrders();
    expect(list.orders.find((order) => order.order_id === '83647')?.state).toBe(
      'fulfilled',
    );
  });

  it('rejects confirmOrder unless the order is to_pick', async () => {
    const client = createFakeClient();

    await expect(client.confirmOrder('83663')).rejects.toThrow(
      'order is not ready to pick',
    );

    vi.useFakeTimers();
    await expect(client.confirmOrder('83647')).resolves.toBeUndefined();
    await expect(client.confirmOrder('83647')).resolves.toBeUndefined();
    await vi.advanceTimersByTimeAsync(500);
    await expect(client.confirmOrder('83647')).resolves.toBeUndefined();
  });
});

describe('createFakeClient publish', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  async function drainPublish(client: ReturnType<typeof createFakeClient>) {
    await client.createPublish();
    vi.advanceTimersByTime(60_000);
    return client.getPublish();
  }

  it('reports no run and seeded pending SKUs before the first trigger', async () => {
    const client = createFakeClient();

    const response = await client.getPublish();

    expect(response.status).toBeNull();
    expect(response.started_at).toBeNull();
    expect(response.finished_at).toBeNull();
    expect(response.pending_sku_count).toBeGreaterThan(0);
  });

  it('drains dirty SKUs over time until the run succeeds', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    const before = await client.getPublish();

    await client.createPublish();
    const started = await client.getPublish();
    expect(started.status).toBe('running');
    expect(started.pending_sku_count).toBe(before.pending_sku_count);
    expect(started.published_sku_count).toBe(0);

    vi.advanceTimersByTime(1000);
    const mid = await client.getPublish();
    expect(mid.status).toBe('running');
    expect(mid.published_sku_count).toBe(2);
    expect(mid.pending_sku_count).toBe(before.pending_sku_count - 2);

    vi.advanceTimersByTime(60_000);
    const done = await client.getPublish();
    expect(done.status).toBe('succeeded');
    expect(done.published_sku_count).toBe(before.pending_sku_count);
    expect(done.pending_sku_count).toBe(0);
    expect(done.finished_at).not.toBeNull();
  });

  it('keeps the existing run when triggered while one is running', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();

    await client.createPublish();
    const first = await client.getPublish();
    vi.advanceTimersByTime(1000);
    await client.createPublish();
    const second = await client.getPublish();

    expect(second.status).toBe('running');
    expect(second.started_at).toBe(first.started_at);
    expect(second.pending_sku_count).toBe(first.pending_sku_count - 2);
    expect(second.published_sku_count).toBe(2);
  });

  it('starts a fresh run after the previous run completed', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    await drainPublish(client);

    const brainstormSkus = await client.findSkus({
      game: 'mtg',
      search: 'brainstorm',
    });
    const skuId = brainstormSkus.skus[0].sku_id;
    const units = await findAllUnits(client, skuId);
    const unit = units.find((entry) => entry.status === 'in_stock');
    await client.deleteUnit(skuId, unit!.sequence_number);

    await client.createPublish();
    const rerun = await client.getPublish();
    expect(rerun.status).toBe('running');
    expect(rerun.pending_sku_count).toBe(1);
    expect(rerun.published_sku_count).toBe(0);
  });

  it('completes immediately when nothing is pending', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    await drainPublish(client);

    await client.createPublish();
    const response = await client.getPublish();

    expect(response.status).toBe('succeeded');
    expect(response.published_sku_count).toBe(0);
    expect(response.pending_sku_count).toBe(0);
    expect(response.finished_at).toBe(response.started_at);
  });

  it('marks SKUs dirty on adjustments but not on confirmed pulls', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    await drainPublish(client);
    expect((await client.getPublish()).pending_sku_count).toBe(0);

    await client.confirmOrder('83647');
    expect((await client.getPublish()).pending_sku_count).toBe(0);

    const brainstormSkus = await client.findSkus({
      game: 'mtg',
      search: 'brainstorm',
    });
    const skuId = brainstormSkus.skus[0].sku_id;
    const units = (await findAllUnits(client, skuId)).filter(
      (entry) => entry.status === 'in_stock',
    );
    await client.deleteUnit(skuId, units[0].sequence_number);
    expect((await client.getPublish()).pending_sku_count).toBe(1);

    await client.updateUnit(skuId, units[1].sequence_number, 'LP');
    expect((await client.getPublish()).pending_sku_count).toBe(2);
  });

  it('marks keeper SKUs dirty when an import is confirmed', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    await drainPublish(client);

    await client.confirmImport('fake-import-2');
    await client.getImport('fake-import-2');
    await client.getImport('fake-import-2');

    const response = await client.getPublish();
    expect(response.pending_sku_count).toBeGreaterThan(0);
  });
});

describe('createFakeClient repricing', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('reports no run before repricing starts', async () => {
    const client = createFakeClient();

    await expect(client.getRepricing()).resolves.toBeNull();
  });

  it('checks candidates in batches and dirties in-stock SKUs', async () => {
    vi.useFakeTimers();
    const client = createFakeClient();
    await client.updatePricing({ price_floor: '1000.00' });

    await client.createRepricing();
    await expect(client.getRepricing()).resolves.toMatchObject({
      status: 'queued',
      processed_sku_count: 0,
    });
    await client.createRepricing();
    await expect(client.getRepricing()).resolves.toMatchObject({
      status: 'running',
      processed_sku_count: 0,
    });

    vi.advanceTimersByTime(1000);
    const completed = await client.getRepricing();
    expect(completed?.status).toBe('succeeded');
    expect(completed?.processed_sku_count).toBeGreaterThan(0);
    expect(completed?.finished_at).not.toBeNull();
    expect((await client.getPublish()).pending_sku_count).toBeGreaterThan(0);

    await client.createPublish();
    vi.advanceTimersByTime(60_000);
    await client.getPublish();
    const firstPage = await client.findSkus({ game: 'mtg' });
    expect(firstPage.skus.map((sku) => sku.price)).toContain(1000);
  });
});

describe('createFakeClient settings', () => {
  it('stores only track_orders_after', async () => {
    const client = createFakeClient();

    expect(await client.getOrderSettings()).toEqual({
      track_orders_after: null,
    });

    await client.updateOrderSettings({
      track_orders_after: 1723363200,
    });

    expect(await client.getOrderSettings()).toEqual({
      track_orders_after: 1723363200,
    });
  });
});

describe('createFakeClient FetchTCG account', () => {
  it('keeps account metadata separate from settings', async () => {
    const client = createFakeClient();

    await expect(client.getFetchTcgAccount()).resolves.toBeNull();

    const saved = await client.updateFetchTcgCredentials({
      refresh_token: 'candidate-token',
    });
    expect(saved.seller_username).toBe('demo-seller');
    expect(typeof saved.credentials_updated_at).toBe('number');
    await expect(client.getFetchTcgAccount()).resolves.toEqual(saved);

    const replacement = await client.updateFetchTcgCredentials({
      refresh_token: 'replacement-token',
    });
    expect(replacement.seller_username).toBe('demo-seller');
    await expect(client.getFetchTcgAccount()).resolves.toEqual(replacement);

    await client.updateOrderSettings({ track_orders_after: 1723363200 });
    await expect(client.getFetchTcgAccount()).resolves.toEqual(replacement);
    await expect(client.getOrderSettings()).resolves.toEqual({
      track_orders_after: 1723363200,
    });
  });

  it('returns copies of saved account metadata', async () => {
    const client = createFakeClient();
    const saved = await client.updateFetchTcgCredentials({
      refresh_token: 'candidate-token',
    });
    saved.seller_username = 'changed';

    await expect(client.getFetchTcgAccount()).resolves.toEqual({
      seller_username: 'demo-seller',
      credentials_updated_at: saved.credentials_updated_at,
    });
  });
});

describe('createFakeClient pricing', () => {
  it('returns the default, normalizes saved floors, and allows zero', async () => {
    const client = createFakeClient();

    await expect(client.getPricing()).resolves.toEqual({ price_floor: '0.25' });
    await expect(client.updatePricing({ price_floor: '1.2' })).resolves.toEqual(
      { price_floor: '1.20' },
    );
    await expect(client.getPricing()).resolves.toEqual({
      price_floor: '1.20',
    });
    await expect(client.updatePricing({ price_floor: '0' })).resolves.toEqual({
      price_floor: '0.00',
    });
  });

  it('keeps pricing state local to each client and does not enqueue publish work', async () => {
    const firstClient = createFakeClient();
    const secondClient = createFakeClient();
    const initialPublish = await firstClient.getPublish();
    const initialSkus = await firstClient.findSkus({ game: 'mtg' });

    await firstClient.updatePricing({ price_floor: '0.50' });

    await expect(firstClient.getPricing()).resolves.toEqual({
      price_floor: '0.50',
    });
    await expect(secondClient.getPricing()).resolves.toEqual({
      price_floor: '0.25',
    });
    await expect(firstClient.getPublish()).resolves.toEqual(initialPublish);
    await expect(firstClient.findSkus({ game: 'mtg' })).resolves.toEqual(
      initialSkus,
    );
  });

  it('rejects negative amounts and more than two fractional digits', async () => {
    const client = createFakeClient();

    await expect(
      client.updatePricing({ price_floor: '-0.01' }),
    ).rejects.toThrow(
      'price_floor must be a nonnegative decimal with at most two places',
    );
    await expect(
      client.updatePricing({ price_floor: '0.501' }),
    ).rejects.toThrow(
      'price_floor must be a nonnegative decimal with at most two places',
    );
    await expect(client.getPricing()).resolves.toEqual({
      price_floor: '0.25',
    });
  });
});
