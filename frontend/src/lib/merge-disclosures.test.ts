import { describe, expect, it } from 'vitest';
import type { DisclosureItem, DisclosureList } from './disclosures';
import { mergeDisclosures } from './merge-disclosures';

function item(rceptNo: string, corpName = '가나전자'): DisclosureItem {
  return {
    rceptNo,
    corpName,
    typeLabel: '유상증자',
    marketText: '코스닥',
    correction: false,
    seenAtText: '09:12',
  };
}

function list(date: string, ...rceptNos: string[]): DisclosureList {
  return { date, items: rceptNos.map((rceptNo) => item(rceptNo)) };
}

const numbers = (merged: DisclosureList) => merged.items.map(({ rceptNo }) => rceptNo);

describe('REQ-WEB-30 새 공시만 추가', () => {
  it('새 공시를 받은 순서대로 맨 위에 더한다', () => {
    const merged = mergeDisclosures(
      list('2026-12-23', '2', '1'),
      list('2026-12-23', '4', '3', '2', '1'),
    );

    expect(numbers(merged)).toEqual(['4', '3', '2', '1']);
  });

  it('이미 보이는 공시는 다시 더하거나 바꾸지 않는다', () => {
    const current = list('2026-12-23', '1');
    const next = { date: '2026-12-23', items: [item('2'), item('1', '이름이 바뀐 회사')] };

    const merged = mergeDisclosures(current, next);

    expect(numbers(merged)).toEqual(['2', '1']);
    expect(merged.items[1].corpName).toBe('가나전자');
  });

  it('응답에서 빠진 공시도 지우지 않는다', () => {
    const merged = mergeDisclosures(list('2026-12-23', '2', '1'), list('2026-12-23', '3', '2'));

    expect(numbers(merged)).toEqual(['3', '2', '1']);
  });

  it('새 공시가 없으면 보이던 목록을 그대로 돌려준다', () => {
    const current = list('2026-12-23', '2', '1');

    expect(mergeDisclosures(current, list('2026-12-23', '2', '1'))).toBe(current);
  });

  it('비어 있던 목록에는 받은 공시가 모두 들어간다', () => {
    const merged = mergeDisclosures(list('2026-12-23'), list('2026-12-23', '2', '1'));

    expect(numbers(merged)).toEqual(['2', '1']);
  });

  it('날짜가 다음 날로 바뀌면 어제 공시를 비우고 새 날의 목록으로 바꾼다', () => {
    const next = list('2026-12-24', '5');

    expect(mergeDisclosures(list('2026-12-23', '2', '1'), next)).toEqual(next);
    expect(mergeDisclosures(list('2026-12-23', '2', '1'), list('2026-12-24')).items).toEqual([]);
  });

  it('늦게 도착한 어제 응답은 쓰지 않는다', () => {
    const current = list('2026-12-24', '5');

    expect(mergeDisclosures(current, list('2026-12-23', '2', '1'))).toBe(current);
  });
});
