export function formatSetNumber(
  setCode: string | null,
  collectorNumber: string,
  setName?: string,
): string {
  if (setCode) {
    return `${setCode.toUpperCase()}#${collectorNumber}`;
  }
  return setName ? `${setName} · #${collectorNumber}` : `#${collectorNumber}`;
}
