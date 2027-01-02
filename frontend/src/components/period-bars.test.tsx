// @vitest-environment jsdom
import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { StatWindow } from '@/lib/disclosure-detail';
import type { PeriodStat } from '@/lib/stat-list';
import { PeriodBars } from './period-bars';

const ZERO_LINE = '공시 전 주가 0%';
const TABLE_ONLY = '기간마다 기준이 달라 표로만 보여드려요.';
const ALL_MARKET = '전체 시장 기준';

const WINDOWS: PeriodStat[] = [
  stat(0, '615건', [0.0243, '+2.4%'], [0.0031, '+0.3%']),
  stat(1, '614건', [0.0331, '+3.3%'], [0.0042, '+0.4%']),
  stat(5, '612건', [0.0262, '+2.6%'], [-0.0068, '−0.7%']),
  stat(20, '603건', [0.0091, '+0.9%'], [-0.0341, '−3.4%']),
];

function stat(
  win: StatWindow,
  sampleText: string,
  [mean, meanText]: [number, string],
  [median, medianText]: [number, string],
): PeriodStat {
  return { win, sampleText, allMarketBasis: false, mean, meanText, median, medianText };
}

const basis = (...allMarket: boolean[]) =>
  WINDOWS.map((window, index) => ({ ...window, allMarketBasis: allMarket[index] }));

function open(windows: PeriodStat[] = WINDOWS, win: StatWindow = 5) {
  const onSelect = vi.fn();
  render(
    <PeriodBars
      windows={windows}
      scale={{ low: -0.16, high: 0.1 }}
      win={win}
      onSelect={onSelect}
    />,
  );
  return onSelect;
}

const row = (name: string) => screen.getByRole('button', { name }).closest('tr');

describe('REQ-WEB-41 기간 막대', () => {
  it('네 기간의 건수와 평균, 중앙값을 API 글자 그대로 보인다', () => {
    open();

    for (const [name, ...texts] of [
      ['당일', '615건', '+2.4%', '+0.3%'],
      ['1일 뒤', '614건', '+3.3%', '+0.4%'],
      ['5일 뒤', '612건', '+2.6%', '−0.7%'],
      ['20일 뒤', '603건', '+0.9%', '−3.4%'],
    ])
      for (const text of texts) expect(row(name)).toHaveTextContent(text);
  });

  it('고른 기간만 눌린 상태이고, 다른 기간을 누르면 알린다', () => {
    const onSelect = open();

    expect(screen.getByRole('button', { pressed: true })).toHaveTextContent('5일 뒤');
    fireEvent.click(screen.getByRole('button', { name: '20일 뒤' }));

    expect(onSelect).toHaveBeenCalledWith(20);
  });

  it('중앙값 설명에는 고른 기간의 건수를 쓴다', () => {
    open(WINDOWS, 20);

    expect(screen.getByText(/크기 순서로/)).toHaveTextContent(
      '중앙값 603건을 크기 순서로 세웠을 때 한가운데 값이에요.',
    );
  });

  it('네 기간이 모두 시장별 통계면 막대를 그린다', () => {
    open();

    expect(screen.getByText(ZERO_LINE)).toBeInTheDocument();
    expect(screen.queryByText(TABLE_ONLY)).not.toBeInTheDocument();
    expect(screen.queryByText(ALL_MARKET)).not.toBeInTheDocument();
  });

  it('네 기간이 모두 전체 시장 통계로 바뀌었으면 막대와 함께 한 번 알린다', () => {
    open(basis(true, true, true, true));

    expect(screen.getByText(ZERO_LINE)).toBeInTheDocument();
    expect(screen.getAllByText(ALL_MARKET)).toHaveLength(1);
  });

  it('한 기간이라도 기준이 다르면 표만 보이고 바뀐 기간에 적는다', () => {
    open(basis(false, false, false, true));

    expect(screen.getByText(TABLE_ONLY)).toBeInTheDocument();
    expect(screen.queryByText(ZERO_LINE)).not.toBeInTheDocument();
    expect(screen.getAllByText(ALL_MARKET)).toHaveLength(1);
    expect(row('20일 뒤')).toHaveTextContent(ALL_MARKET);
    expect(row('5일 뒤')).toHaveTextContent('+2.6%');
  });
});
