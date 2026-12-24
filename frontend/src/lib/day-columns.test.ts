import { describe, expect, it } from 'vitest';
import { dayColumns } from './day-columns';
import type { DisclosureItem } from './disclosures';

function item(rceptNo: string, overrides: Partial<DisclosureItem> = {}): DisclosureItem {
  return {
    rceptNo,
    corpName: '가나전자',
    typeLabel: '유상증자',
    marketText: '코스닥',
    correction: false,
    seenAtText: '09:12',
    ...overrides,
  };
}

const columnsAt = (...times: (string | null)[]) =>
  dayColumns(times.map((seenAtText, index) => item(String(index + 1), { seenAtText })));

const filled = (...times: (string | null)[]) =>
  columnsAt(...times)
    .filter(({ items }) => items.length > 0)
    .map(({ startText, endText, items }) => [startText, endText, items.length]);

const range = (...times: (string | null)[]) => {
  const columns = columnsAt(...times);
  return [columns[0].startText, columns[columns.length - 1].endText, columns.length];
};

describe('REQ-WEB-37 하루를 30분 칸으로 나누기', () => {
  it('08시부터 19시까지 22칸이고 빈 칸도 둔다', () => {
    expect(range('08:00', '18:59')).toEqual(['08:00', '19:00', 22]);
  });

  it('30분 정각은 뒤 칸에 넣는다', () => {
    expect(filled('08:29', '08:30')).toEqual([
      ['08:00', '08:30', 1],
      ['08:30', '09:00', 1],
    ]);
  });

  it('같은 칸의 공시를 모두 담는다', () => {
    expect(filled('15:30', '15:47', '15:59')).toEqual([['15:30', '16:00', 3]]);
  });

  it('08시보다 이른 공시가 있으면 그 시각이 든 시간부터 시작한다', () => {
    expect(range('07:59')).toEqual(['07:00', '19:00', 24]);
    expect(filled('07:59')).toEqual([['07:30', '08:00', 1]]);
  });

  it('19시부터의 공시가 있으면 그 시각이 든 시간까지 늘린다', () => {
    expect(range('19:00')).toEqual(['08:00', '20:00', 24]);
    expect(filled('19:00')).toEqual([['19:00', '19:30', 1]]);
  });

  it('자정 직전의 공시는 24:00에 끝나는 칸에 넣는다', () => {
    expect(range('23:59')).toEqual(['08:00', '24:00', 32]);
    expect(filled('23:59')).toEqual([['23:30', '24:00', 1]]);
  });

  it('수집 시각이 없는 공시는 넣지 않는다', () => {
    expect(filled(null, '09:12')).toEqual([['09:00', '09:30', 1]]);
  });

  it('공시가 없으면 빈 22칸이다', () => {
    expect(range()).toEqual(['08:00', '19:00', 22]);
    expect(filled()).toEqual([]);
  });
});
