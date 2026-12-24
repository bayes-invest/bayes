import type { DisclosureItem } from './disclosures';

export type TypeCount = { typeLabel: string; count: number };

/** 건수가 많은 유형부터. 건수가 같으면 목록에 먼저 나온 유형부터. */
export function countByType(items: DisclosureItem[]): TypeCount[] {
  const counts = new Map<string, number>();
  for (const { typeLabel } of items) {
    if (typeLabel) counts.set(typeLabel, (counts.get(typeLabel) ?? 0) + 1);
  }
  return [...counts]
    .map(([typeLabel, count]) => ({ typeLabel, count }))
    .sort((a, b) => b.count - a.count);
}
