import type { DisclosureItem } from './disclosures';

export type SeenAtGroup = { seenAtText: string | null; items: DisclosureItem[] };

/** 이웃한 같은 시각의 공시를 한 묶음으로 만든다. 순서는 그대로다. */
export function groupBySeenAt(items: DisclosureItem[]): SeenAtGroup[] {
  const groups: SeenAtGroup[] = [];
  for (const item of items) {
    const last = groups.at(-1);
    if (last && last.seenAtText === item.seenAtText) last.items.push(item);
    else groups.push({ seenAtText: item.seenAtText, items: [item] });
  }
  return groups;
}
