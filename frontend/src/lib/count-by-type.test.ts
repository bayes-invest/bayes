import { describe, expect, it } from 'vitest';
import { countByType } from './count-by-type';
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

const typed = (...labels: (string | null)[]) =>
  labels.map((typeLabel, index) => item(String(labels.length - index), { typeLabel }));

describe('REQ-WEB-36 유형별 건수', () => {
  it('건수가 많은 유형부터 센다', () => {
    expect(countByType(typed('무상증자', '유상증자', '유상증자'))).toEqual([
      { typeLabel: '유상증자', count: 2 },
      { typeLabel: '무상증자', count: 1 },
    ]);
  });

  it('건수가 같으면 목록에 먼저 나온 유형이 앞이다', () => {
    const labels = countByType(typed('주식 소각', '무상증자', '무상증자', '주식 소각'));

    expect(labels.map(({ typeLabel }) => typeLabel)).toEqual(['주식 소각', '무상증자']);
  });

  it('정정 공시도 같은 유형으로 센다', () => {
    expect(countByType([item('2', { correction: true }), item('1')])).toEqual([
      { typeLabel: '유상증자', count: 2 },
    ]);
  });

  it('유형 이름이 없는 공시는 유형별 건수에 넣지 않는다', () => {
    expect(countByType(typed(null, '유상증자'))).toEqual([{ typeLabel: '유상증자', count: 1 }]);
  });

  it('빈 목록이면 유형도 없다', () => {
    expect(countByType([])).toEqual([]);
  });
});
