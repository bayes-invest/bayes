import { describe, expect, it } from 'vitest';
import type { DisclosureItem } from './disclosures';
import { groupBySeenAt } from './group-by-seen-at';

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

const at = (rceptNo: string, seenAtText: string | null) => item(rceptNo, { seenAtText });

const shape = (items: DisclosureItem[]) =>
  groupBySeenAt(items).map((group) => [group.seenAtText, group.items.map((i) => i.rceptNo)]);

describe('REQ-WEB-30 같은 시각의 공시 묶기', () => {
  it('같은 시각은 한 묶음, 다른 시각은 다른 묶음이고 순서를 지킨다', () => {
    expect(shape([at('4', '17:31'), at('3', '17:31'), at('2', '17:30'), at('1', '09:00')])).toEqual(
      [
        ['17:31', ['4', '3']],
        ['17:30', ['2']],
        ['09:00', ['1']],
      ],
    );
  });

  it('수집 시각이 없는 공시는 시각 없는 한 묶음이 된다', () => {
    expect(shape([at('3', '09:00'), at('2', null), at('1', null)])).toEqual([
      ['09:00', ['3']],
      [null, ['2', '1']],
    ]);
  });

  it('빈 목록이면 묶음도 없다', () => {
    expect(groupBySeenAt([])).toEqual([]);
  });
});
