import type { DisclosureList } from './disclosures';

/** 서버가 준 순서를 따른다. 이미 보이던 공시는 그대로 두고, 응답에서 빠진 공시는 뒤에 남긴다. */
export function mergeDisclosures<T extends DisclosureList>(current: T, next: T): T {
  if (next.date > current.date) return next;
  if (next.date < current.date) return current;

  const shown = new Map(current.items.map((item) => [item.rceptNo, item]));
  if (next.items.every(({ rceptNo }) => shown.has(rceptNo))) return current;

  const received = new Set(next.items.map(({ rceptNo }) => rceptNo));
  return {
    ...current,
    items: [
      ...next.items.map((item) => shown.get(item.rceptNo) ?? item),
      ...current.items.filter(({ rceptNo }) => !received.has(rceptNo)),
    ],
  };
}
