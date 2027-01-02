import type { ApiResponse } from './disclosures';

export type StatWindow = 0 | 1 | 5 | 20;

export const DEFAULT_WINDOW: StatWindow = 5;
export const WINDOW_NAMES: Record<StatWindow, string> = {
  0: '당일',
  1: '1일 뒤',
  5: '5일 뒤',
  20: '20일 뒤',
};

/** counts는 하락이 큰 구간부터 차례로 8개다. count는 막대 길이에만 쓴다 */
export type StatMeasure = {
  meanText: string;
  medianText: string;
  positiveText: string;
  bins: { count: number; countText: string }[];
};

/** 표본이 모자란 기간은 priceChange와 marketRelative가 null이고 sampleText는 전체 시장의 건수다 */
export type WindowStat = {
  win: StatWindow;
  sampleText: string;
  periodText: string | null;
  allMarketBasis: boolean;
  priceChange: StatMeasure | null;
  marketRelative: StatMeasure | null;
};

export type DetailStats = {
  reason: 'SMALL_SAMPLE' | 'MIXED' | 'UNREAD' | null;
  windows: WindowStat[];
};

/** 글자로만 된 값(자금 목적)은 value가 null이다. key는 가장 중요한 값 하나다 */
export type Fact = { label: string; value: number | null; text: string; key: boolean };

export type DisclosureDetail = {
  rceptNo: string;
  corpName: string;
  marketText: string | null;
  typeName: string;
  correction: boolean;
  filedAtText: string;
  facts: Fact[];
  stats: DetailStats | null;
  statNotice: string | null;
};

export type LoadedDetail = { body: ApiResponse<DisclosureDetail>; settled: boolean };

/** 없는 공시면 null. settled는 백엔드가 캐시해도 된다고 한 응답이다 */
export async function fetchDisclosureDetail(
  { baseUrl, rceptNo }: { baseUrl: string; rceptNo: string },
  init: RequestInit,
): Promise<LoadedDetail | null> {
  const response = await fetch(`${baseUrl}/api/disclosures/${rceptNo}`, init);
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`공시 상세 응답 ${response.status}`);
  return {
    body: await response.json(),
    settled: !response.headers.get('cache-control')?.includes('no-store'),
  };
}
