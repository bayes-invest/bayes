// @vitest-environment jsdom
import { fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { StatWindow } from '@/lib/disclosure-detail';
import type { PeriodStat, StatMarket, TypeStats } from '@/lib/stat-list';
import { StatBoard } from './stat-board';

const NOTICE = '[STAT_NOTICE]';
const WINDOWS: StatWindow[] = [0, 1, 5, 20];

/** 칸마다 다른 글자를 넣어 어느 시장과 기간을 보였는지 확인한다 */
const stat = (tag: string, win: StatWindow, allMarketBasis = false): PeriodStat => ({
  win,
  sampleText: `${tag}${win}건`,
  allMarketBasis,
  mean: 0.01,
  meanText: `${tag}${win} 평균`,
  median: -0.01,
  medianText: `${tag}${win} 중앙`,
});

const market = (name: StatMarket, tag: string, allMarketBasis = false) => ({
  market: name,
  windows: WINDOWS.map((win) => stat(tag, win, allMarketBasis)),
});

const TYPES: TypeStats[] = [
  {
    type: 'RIGHTS_ISSUE',
    sub: 'PUBLIC',
    name: '일반공모 유상증자',
    periodText: '2021년~2025년',
    markets: [market('ALL', '가'), market('KOSPI', '가', true), market('KOSDAQ', '나')],
  },
  {
    type: 'BONUS_ISSUE',
    sub: null,
    name: '무상증자',
    periodText: '2021년~2025년',
    markets: [market('ALL', '다'), market('KOSPI', '라'), market('KOSDAQ', '마')],
  },
];

function open({ pc = false, notice = NOTICE as string | null } = {}) {
  vi.stubGlobal('matchMedia', () => ({
    matches: pc,
    addEventListener: () => {},
    removeEventListener: () => {},
  }));
  return render(<StatBoard types={TYPES} notice={notice} />);
}

const table = () => screen.getByRole('table', { name: '공시 유형별 평균과 중앙값' });
const row = (name: string) => within(table()).getByRole('link', { name }).closest('tr');
const pick = (name: string) => fireEvent.click(screen.getByRole('radio', { name }));
const href = (name: string) => within(table()).getByRole('link', { name }).getAttribute('href');
const panel = () => screen.getByRole('region', { name: /유상증자|무상증자/ });

afterEach(() => vi.unstubAllGlobals());

describe('REQ-WEB-05 통계 화면', () => {
  it('처음에는 전체 시장과 5일 뒤를 보인다', () => {
    open();

    expect(screen.getByRole('radio', { name: '전체' })).toBeChecked();
    expect(screen.getByRole('radio', { name: '5일 뒤' })).toBeChecked();
    expect(row('일반공모 유상증자')).toHaveTextContent('일반공모 유상증자가5건가5 평균가5 중앙');
    expect(row('무상증자')).toHaveTextContent('무상증자다5건다5 평균다5 중앙');
  });

  it('시장과 기간을 고르면 모든 유형의 숫자가 바뀐다', () => {
    open();

    pick('코스닥');
    pick('20일 뒤');

    expect(row('일반공모 유상증자')).toHaveTextContent('일반공모 유상증자나20건나20 평균나20 중앙');
    expect(row('무상증자')).toHaveTextContent('무상증자마20건마20 평균마20 중앙');
  });

  it('REQ-STAT-24 전체 시장 통계로 대신한 유형에만 건수 뒤에 적는다', () => {
    open();

    pick('코스피');

    expect(row('일반공모 유상증자')).toHaveTextContent('가5건, 전체 시장 기준');
    expect(row('무상증자')).not.toHaveTextContent('전체 시장 기준');
  });

  it('유형 화면 주소에 세부 유형과, 기본값이 아닌 시장과 기간을 적는다', () => {
    open();
    expect(href('일반공모 유상증자')).toBe('/stats/RIGHTS_ISSUE?sub=PUBLIC');
    expect(href('무상증자')).toBe('/stats/BONUS_ISSUE');

    pick('코스피');
    pick('20일 뒤');

    expect(href('일반공모 유상증자')).toBe('/stats/RIGHTS_ISSUE?sub=PUBLIC&market=KOSPI&win=20');
    expect(href('무상증자')).toBe('/stats/BONUS_ISSUE?market=KOSPI&win=20');
  });

  it('PC에서는 화면을 옮기지 않고 오른쪽만 고른 유형으로 바꾼다', () => {
    open({ pc: true });
    expect(panel()).toHaveAccessibleName('일반공모 유상증자');

    const moved = fireEvent.click(within(table()).getByRole('link', { name: '무상증자' }));

    expect(moved).toBe(false);
    expect(panel()).toHaveAccessibleName('무상증자');
    expect(panel()).toHaveTextContent('다5 평균');
  });
});

describe('REQ-DIS-15 면책과 통계 고지', () => {
  it('REQ-DIS-07 통계와 함께 API가 준 고지를 보인다', () => {
    open();

    expect(screen.getAllByText(NOTICE).length).toBeGreaterThan(0);
  });

  it.each([null, ''])('고지가 %j이면 통계를 그리지 않는다', (notice) => {
    const { container } = open({ notice });

    expect(container).toBeEmptyDOMElement();
  });
});
