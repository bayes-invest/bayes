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

/** 새 공시가 없으면 받은 상태를 그대로 돌려준다. */
export function receive(state: FeedState, next: DisclosureListView, animate: boolean): FeedState {
  const list = mergeDisclosures(state.list, next);
  if (list === state.list) return state;
  if (list.date !== state.list.date) return openFeed(list);

  const added = list.items.slice(0, list.items.length - state.list.items.length);
  return {
    ...state,
    list,
    typeOrder: [
      ...state.typeOrder,
      ...typeLabels(list).filter((label) => !state.typeOrder.includes(label)),
    ],
    freshRceptNos: animate ? new Set(added.map(({ rceptNo }) => rceptNo)) : NONE,
  };
}

export function selectType(state: FeedState, selectedType: string | null): FeedState {
  return { ...state, selectedType, freshRceptNos: NONE };
}

function typeLabels(list: DisclosureListView): string[] {
  return countByType(list.items).map(({ typeLabel }) => typeLabel);
}
