import { countByType } from './count-by-type';
import type { DisclosureListView } from './disclosures';
import { mergeDisclosures } from './merge-disclosures';

export type FeedState = {
  list: DisclosureListView;
  /** 탭 순서. 누르려는 순간 자리가 바뀌지 않게 처음 순서를 지키고 새 유형은 끝에 붙인다 */
  typeOrder: string[];
  /** null이면 전체 */
  selectedType: string | null;
  /** 방금 들어와 움직임으로 알릴 공시 */
  freshRceptNos: ReadonlySet<string>;
};

const NONE: ReadonlySet<string> = new Set();

export function openFeed(list: DisclosureListView): FeedState {
  return { list, typeOrder: typeLabels(list), selectedType: null, freshRceptNos: NONE };
}

/**
 * 화면을 연 뒤 첫 응답을 합친다. 서버가 그린 목록은 오래된 캐시일 수 있어,
 * 밀린 공시를 새 공시처럼 알리지 않고 탭 순서도 다시 정한다.
 */
export function catchUp(state: FeedState, next: DisclosureListView): FeedState {
  const caught = receive(state, next, false);
  return caught === state || caught.selectedType !== null ? caught : openFeed(caught.list);
}

/** 새 공시가 없으면 받은 상태를 그대로 돌려준다. */
export function receive(state: FeedState, next: DisclosureListView, animate: boolean): FeedState {
  const list = mergeDisclosures(state.list, next);
  if (list === state.list) return state;
  if (list.date !== state.list.date) return openFeed(list);

  const shown = new Set(state.list.items.map(({ rceptNo }) => rceptNo));
  const added = list.items.map(({ rceptNo }) => rceptNo).filter((rceptNo) => !shown.has(rceptNo));
  return {
    ...state,
    list,
    typeOrder: [
      ...state.typeOrder,
      ...typeLabels(list).filter((label) => !state.typeOrder.includes(label)),
    ],
    freshRceptNos: animate ? new Set(added) : NONE,
  };
}

export function selectType(state: FeedState, selectedType: string | null): FeedState {
  return { ...state, selectedType, freshRceptNos: NONE };
}

function typeLabels(list: DisclosureListView): string[] {
  return countByType(list.items).map(({ typeLabel }) => typeLabel);
}
