import type { CatalogCard, Game } from '../api/client';

function normalize(value: string): string {
  return value
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase();
}

export function findScanConfirmationWarnings(
  game: Game,
  card: CatalogCard,
): string[] {
  const qualifierStart = card.name.search(/\(|\[| - /);
  const qualifiers =
    qualifierStart === -1 ? '' : normalize(card.name.slice(qualifierStart));
  const setName = normalize(card.set_name);
  const warnings = [
    ...game.scan_confirmation_name_keywords.filter((keyword) =>
      qualifiers.includes(normalize(keyword)),
    ),
    ...game.scan_confirmation_set_keywords.filter((keyword) =>
      setName.includes(normalize(keyword)),
    ),
  ];
  return [...new Set(warnings)];
}
