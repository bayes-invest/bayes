import { barScale } from './bar-scale';
import { DEFAULT_WINDOW, type StatWindow } from './disclosure-detail';

export type StatMarket = 'ALL' | 'KOSPI' | 'KOSDAQ';

/** mean과 median은 막대의 자리에만 쓴다. 보이는 숫자는 표시 문자열이다 (REQ-WEB-34) */
export type PeriodStat = {
  win: StatWindow;
  sampleText: string;
  /** 시장 표본이 모자라 전체 시장 통계로 대신했다 (REQ-STAT-24) */
  allMarketBasis: boolean;
  mean: number;
  meanText: string;
  median: number;
  medianText: string;
};

export type TypeStats = {
  type: string;
  /** 세부 유형으로 나누지 않는 유형은 null */
  sub: string | null;
  name: string;
  periodText: string;
  markets: { market: StatMarket; windows: PeriodStat[] }[];
};

/** 보일 유형이 없으면 periodText가 null이다 */
export type StatList = { periodText: string | null; types: TypeStats[]; statNotice: string | null };

export type StatChoice = { market: StatMarket; win: StatWindow };

export const WINDOWS: StatWindow[] = [0, 1, 5, 20];
export const MARKET_NAMES: Record<StatMarket, string> = {
  ALL: '전체',
  KOSPI: '코스피',
  KOSDAQ: '코스닥',
};
export const MARKETS = Object.keys(MARKET_NAMES) as StatMarket[];
const DEFAULT_MARKET: StatMarket = 'ALL';

/** 주소에 적힌 시장과 기간. 없거나 모르는 값이면 기본값이다 */
export function choiceOf(params: Pick<URLSearchParams, 'get'> | null): StatChoice {
  const market = params?.get('market');
  const win = params?.get('win');
  return {
    market: MARKETS.find((each) => each === market) ?? DEFAULT_MARKET,
    win: WINDOWS.find((each) => String(each) === win) ?? DEFAULT_WINDOW,
  };
}

export const statListHref = (choice: StatChoice) => `/stats${queryOf(null, choice)}`;

export const statHref = ({ type, sub }: Pick<TypeStats, 'type' | 'sub'>, choice: StatChoice) =>
  `/stats/${type}${queryOf(sub, choice)}`;

/** 기본값인 시장과 기간은 적지 않는다 */
function queryOf(sub: string | null, { market, win }: StatChoice) {
  const query = new URLSearchParams({
    ...(sub && { sub }),
    ...(market !== DEFAULT_MARKET && { market }),
    ...(win !== DEFAULT_WINDOW && { win: String(win) }),
  }).toString();
  return query && `?${query}`;
}

export const windowsOf = ({ markets }: TypeStats, market: StatMarket) =>
  markets.find((each) => each.market === market)?.windows ?? [];

/** 모든 유형, 시장, 기간을 담은 눈금. 어느 화면에서나 같은 길이가 같은 변화다 (REQ-WEB-41) */
export const scaleOf = (types: TypeStats[]) =>
  barScale(
    types
      .flatMap(({ markets }) => markets)
      .flatMap(({ windows }) => windows)
      .flatMap(({ mean, median }) => [mean, median]),
  );
