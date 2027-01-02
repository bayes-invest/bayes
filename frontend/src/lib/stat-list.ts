import type { StatWindow } from './disclosure-detail';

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
