import { describe, expect, it } from 'vitest';
import type { DisclosureListView } from './disclosures';
import { catchUp, openFeed, receive, selectType } from './feed-state';

function view(...rows: [rceptNo: string, typeLabel: string, seenAtText: string][]) {
  const items = rows.map(([rceptNo, typeLabel, seenAtText]) => ({
    rceptNo,
    corpName: '가나전자',
    typeLabel,
    marketText: '코스닥',
    correction: false,
    seenAtText,
  }));
  return { date: '2026-12-23', dateText: '2026년 12월 23일', items } satisfies DisclosureListView;
}

const rceptNos = (list: DisclosureListView) => list.items.map(({ rceptNo }) => rceptNo);

const MORNING = view(['1', '주식 소각', '08:40']);
const AFTERNOON = view(
  ['4', '유상증자', '15:31'],
  ['3', '유상증자', '15:30'],
  ['2', '무상증자', '09:12'],
  ['1', '주식 소각', '08:40'],
);

describe('REQ-WEB-30 새 공시 알리기', () => {
  it('열려 있는 동안 들어온 공시만 새 공시로 알린다', () => {
    const state = receive(openFeed(MORNING), AFTERNOON, true);

    expect([...state.freshRceptNos]).toEqual(['4', '3', '2']);
  });

  it('아래를 읽는 중이면 움직임 없이 넣는다', () => {
    expect(receive(openFeed(MORNING), AFTERNOON, false).freshRceptNos.size).toBe(0);
  });

  it('늦게 나타난 이른 시각의 공시는 제 시각 자리에 넣는다', () => {
    const before = view(['4', '유상증자', '15:31'], ['1', '주식 소각', '08:40']);

    const state = receive(openFeed(before), AFTERNOON, true);

    expect(rceptNos(state.list)).toEqual(['4', '3', '2', '1']);
    expect([...state.freshRceptNos]).toEqual(['3', '2']);
  });
});

describe('REQ-WEB-36 화면을 연 뒤 첫 응답', () => {
  it('밀린 공시를 새 공시로 알리지 않고 탭을 건수 순으로 다시 정한다', () => {
    const state = catchUp(openFeed(MORNING), AFTERNOON);

    expect(state.freshRceptNos.size).toBe(0);
    expect(state.typeOrder).toEqual(['유상증자', '무상증자', '주식 소각']);
  });

  it('이미 유형을 골랐으면 고른 유형과 탭 자리를 지킨다', () => {
    const state = catchUp(selectType(openFeed(MORNING), '주식 소각'), AFTERNOON);

    expect(state.selectedType).toBe('주식 소각');
    expect(state.typeOrder[0]).toBe('주식 소각');
  });

  it('새 공시가 없으면 그대로 둔다', () => {
    const state = openFeed(AFTERNOON);

    expect(catchUp(state, AFTERNOON)).toBe(state);
  });
});
