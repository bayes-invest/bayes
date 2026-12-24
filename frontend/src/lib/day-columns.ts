import type { DisclosureItem } from './disclosures';

export type DayColumn = { startText: string; endText: string; items: DisclosureItem[] };

const FIRST_HOUR = 8;
const LAST_HOUR = 19;
const COLUMN_MINUTES = 30;

/** 08~19시를 30분 칸으로 나눈다. 그 밖의 공시가 있으면 한 시간 단위로 늘린다. */
export function dayColumns(items: DisclosureItem[]): DayColumn[] {
  const timed = items.flatMap((item) =>
    item.seenAtText ? [{ item, minutes: toMinutes(item.seenAtText) }] : [],
  );
  const hours = timed.map(({ minutes }) => Math.floor(minutes / 60));
  const start = Math.min(FIRST_HOUR, ...hours) * 60;
  const end = Math.max(LAST_HOUR, ...hours.map((hour) => hour + 1)) * 60;

  const columns = Array.from({ length: (end - start) / COLUMN_MINUTES }, (_, index): DayColumn => {
    const from = start + index * COLUMN_MINUTES;
    return { startText: toText(from), endText: toText(from + COLUMN_MINUTES), items: [] };
  });
  for (const { item, minutes } of timed) {
    columns[Math.floor((minutes - start) / COLUMN_MINUTES)].items.push(item);
  }
  return columns;
}

/** HH:mm */
function toMinutes(text: string): number {
  const [hour, minute] = text.split(':').map(Number);
  return hour * 60 + minute;
}

function toText(minutes: number): string {
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${pad(Math.floor(minutes / 60))}:${pad(minutes % 60)}`;
}
