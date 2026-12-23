import type { DisclosureList } from './disclosures';

export function mergeDisclosures<T extends DisclosureList>(current: T, next: T): T {
  if (next.date > current.date) return next;
  if (next.date < current.date) return current;

  const seen = new Set(current.items.map(({ rceptNo }) => rceptNo));
  const added = next.items.filter(({ rceptNo }) => !seen.has(rceptNo));
  return added.length === 0 ? current : { ...current, items: [...added, ...current.items] };
}
