// @vitest-environment jsdom
import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { DetailStats, StatMeasure, StatWindow, WindowStat } from '@/lib/disclosure-detail';
import { StatSection } from './stat-section';

const NOTICE = '[STAT_NOTICE]';
const TYPE = '제3자배정 유상증자';

function measure(
  [meanText, medianText, positiveText]: [string, string, string],
  counts: number[],
): StatMeasure {
  const bins = counts.map((count) => ({ count, countText: `${count}건` }));
  return { meanText, medianText, positiveText, bins };
}

const FIVE: WindowStat = {
  win: 5,
  sampleText: '612건',
  periodText: '2021년~2025년',
  allMarketBasis: false,
  priceChange: measure(['+1.5%', '−0.8%', '45%'], [48, 56, 97, 131, 112, 72, 39, 57]),
  marketRelative: measure(['+1.8%p', '−0.6%p', '46%'], [41, 52, 94, 141, 118, 71, 38, 57]),
};

const TWENTY: WindowStat = {
  win: 20,
  sampleText: '603건',
  periodText: '2021년~2024년',
  allMarketBasis: true,
  priceChange: measure(['+0.4%', '−2.9%', '43%'], [109, 71, 82, 79, 70, 58, 45, 89]),
  marketRelative: measure(['+0.9%p', '−2.2%p', '44%'], [92, 73, 86, 85, 76, 59, 43, 89]),
};

function small(win: StatWindow, sampleText: string): WindowStat {
  return {
    win,
    sampleText,
    periodText: null,
    allMarketBasis: false,
    priceChange: null,
    marketRelative: null,
  };
}

const STATS: DetailStats = {
  reason: null,
  windows: [{ ...FIVE, win: 0, sampleText: '615건' }, { ...FIVE, win: 1 }, FIVE, TWENTY],
};

const open = (stats: DetailStats | null = STATS, typeName = TYPE) =>
  render(<StatSection typeName={typeName} stats={stats} notice={NOTICE} />);

const heading = () => screen.getByRole('heading', { level: 2 });
const pick = (name: string) => fireEvent.click(screen.getByRole('radio', { name }));
const toggleMarket = () => fireEvent.click(screen.getByRole('switch', { name: '시장 대비' }));
const figure = (name: string) =>
  screen.getAllByText(name, { selector: 'dt' })[0].nextElementSibling?.textContent;
const figures = () => ['평균', '중앙값', '양(+)인 비율'].map(figure);
const rows = () => screen.getAllByRole('row').map((row) => row.textContent);

const fetchMock = vi.fn<typeof fetch>();

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
  fetchMock.mockReset();
});

describe('REQ-WEB-39 통계 구역', () => {
  it('처음에는 실제 주가 변화와 5일 뒤를 보인다', () => {
    open();

    expect(heading()).toHaveTextContent(
      /^과거 제3자배정 유상증자 공시,\s*그 뒤 주가는 어땠나요\?$/,
    );
    expect(screen.getByRole('radio', { name: '5일 뒤' })).toBeChecked();
    expect(screen.getByRole('switch', { name: '시장 대비' })).not.toBeChecked();
    expect(screen.getByText('공시 전 마지막 종가와 비교했어요.')).toBeInTheDocument();
    expect(screen.getByText(/공시 612건을 모았어요/)).toHaveTextContent(
      '2021년~2025년 공시 612건을 모았어요',
    );
    expect(figures()).toEqual(['+1.5%', '−0.8%', '45%']);
  });

  it('기간은 당일, 1일, 5일, 20일 뒤 차례다', () => {
    open();

    expect(screen.getByRole('group', { name: '기간' })).toBeInTheDocument();
    for (const name of ['당일', '1일 뒤', '5일 뒤', '20일 뒤']) {
      expect(screen.getByRole('radio', { name })).toBeInTheDocument();
    }
    expect(screen.getAllByRole('radio')).toHaveLength(4);
  });

  it('기간을 바꾸면 숫자, 분포, 표본 수와 기간이 함께 바뀌고 API를 다시 부르지 않는다', () => {
    open();
    pick('20일 뒤');

    expect(screen.getByText(/공시 603건을 모았어요/)).toHaveTextContent(
      '2021년~2024년 공시 603건을 모았어요',
    );
    expect(figures()).toEqual(['+0.4%', '−2.9%', '43%']);
    expect(rows()[1]).toBe('15% 넘게109건');
    expect(screen.getByText(/크기 순서로 세웠을 때/)).toHaveTextContent(/^603건을/);
    expect(screen.getByText(/0보다 컸던 공시의 비율/)).toHaveTextContent(/^603건 가운데/);
    expect(screen.queryByText(/612건/)).not.toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('시장 대비를 켜면 값의 뜻, 숫자, 분포의 제목과 단위가 바뀐다', () => {
    open();
    toggleMarket();

    expect(screen.getByText('주가 변화에서 시장 변화를 뺀 값이에요.')).toBeInTheDocument();
    expect(screen.queryByText('공시 전 마지막 종가와 비교했어요.')).not.toBeInTheDocument();
    expect(figures()).toEqual(['+1.8%p', '−0.6%p', '46%']);
    expect(rows()).toEqual([
      '시장 대비 하락',
      '15%p 넘게41건',
      '10~15%p52건',
      '5~10%p94건',
      '0~5%p141건',
      '시장 대비 상승',
      '0~5%p118건',
      '5~10%p71건',
      '10~15%p38건',
      '15%p 이상57건',
    ]);
  });

  it('기간을 바꿔도 시장 대비는 켜진 채다', () => {
    open();
    toggleMarket();
    pick('20일 뒤');

    expect(screen.getByRole('switch', { name: '시장 대비' })).toBeChecked();
    expect(figures()).toEqual(['+0.9%p', '−2.2%p', '44%']);
  });

  it('전체 시장 통계로 대신한 기간에만 전체 시장 기준을 보인다 (REQ-STAT-24)', () => {
    open();
    expect(screen.queryByText(/전체 시장 기준/)).not.toBeInTheDocument();

    pick('20일 뒤');

    expect(screen.getByText(/전체 시장 기준/)).toBeInTheDocument();
  });

  it('주가 데이터 출처 두 곳에 링크를 건다 (REQ-DATA-15)', () => {
    open();

    expect(screen.getByRole('link', { name: '주식시세정보' })).toHaveAttribute(
      'href',
      'https://www.data.go.kr/data/15094808/openapi.do',
    );
    expect(screen.getByRole('link', { name: '지수시세정보' })).toHaveAttribute(
      'href',
      'https://www.data.go.kr/data/15094807/openapi.do',
    );
  });
});

describe('REQ-DIS-13 분포', () => {
  it('하락과 상승 네 구간씩 건수를 표로 보인다', () => {
    open();

    expect(
      screen.getByRole('table', { name: '구간마다 공시가 몇 건이었는지 세었어요' }),
    ).toBeInTheDocument();
    expect(rows()).toEqual([
      '하락',
      '15% 넘게48건',
      '10~15%56건',
      '5~10%97건',
      '0~5%131건',
      '상승',
      '0~5%112건',
      '5~10%72건',
      '10~15%39건',
      '15% 이상57건',
    ]);
  });
});

describe('REQ-WEB-39 분포 막대의 길이', () => {
  const barOf = (name: string, index = 0) =>
    screen.getAllByRole('rowheader', { name })[index].nextElementSibling?.firstElementChild;
  const lengthOf = (name: string, index = 0) =>
    parseFloat((barOf(name, index) as HTMLElement).style.width);

  it('네 기간과 시장 대비를 통틀어 가장 많은 건수만 막대가 가득 찬다', () => {
    open();
    expect(lengthOf('0~5%')).toBeCloseTo((131 / 141) * 100);

    toggleMarket();
    expect(lengthOf('0~5%p')).toBe(100);

    pick('20일 뒤');
    expect(lengthOf('15%p 넘게')).toBeCloseTo((92 / 141) * 100);
  });

  it('기간과 시장 대비가 달라도 같은 건수는 같은 길이다', () => {
    open();
    pick('20일 뒤');
    const seventyOne = lengthOf('10~15%');

    toggleMarket();
    pick('5일 뒤');

    expect(lengthOf('5~10%p', 1)).toBe(seventyOne);
  });

  it('표본이 모자란 기간이 있어도 나머지 기간의 최댓값에 맞춘다', () => {
    open({ reason: null, windows: [small(0, '29건'), FIVE, TWENTY] });
    pick('20일 뒤');

    expect(lengthOf('15% 넘게')).toBeCloseTo((109 / 141) * 100);
  });

  it('0건이면 막대를 그리지 않고 1건이면 그린다', () => {
    const priceChange = measure(['+1.5%', '−0.8%', '45%'], [0, 1, 97, 131, 112, 72, 39, 57]);
    open({ reason: null, windows: [{ ...FIVE, priceChange }, TWENTY] });

    expect(rows()[1]).toBe('15% 넘게0건');
    expect(barOf('15% 넘게') ?? null).toBeNull();
    expect(lengthOf('10~15%')).toBeGreaterThan(0);
  });
});

describe('REQ-WEB-39 통계를 보일 수 없을 때', () => {
  function expectNoStats() {
    expect(screen.queryByRole('radio')).not.toBeInTheDocument();
    expect(screen.queryByRole('switch')).not.toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
    expect(screen.queryByText(NOTICE)).not.toBeInTheDocument();
    expect(screen.queryByText(/주가 데이터/)).not.toBeInTheDocument();
  }

  it('모든 기간의 표본이 30건 미만이면 5일 뒤의 건수로 이유를 보인다', () => {
    const windows = [small(0, '4건'), small(1, '4건'), small(5, '3건'), small(20, '2건')];
    open({ reason: 'SMALL_SAMPLE', windows }, '공모 전환사채');

    expect(heading()).toHaveTextContent(/^과거 통계가 없어요$/);
    expect(
      screen.getByText('비교할 수 있는 과거 공모 전환사채 공시가 3건뿐이에요.'),
    ).toBeInTheDocument();
    expect(screen.getByText('통계는 30건부터 보여드려요.')).toBeInTheDocument();
    expectNoStats();
  });

  it('한 기간만 모자라면 탭을 남기고 그 기간의 숫자와 분포 자리에 이유를 보인다', () => {
    open({ reason: null, windows: [...STATS.windows.slice(0, 3), small(20, '29건')] });
    pick('20일 뒤');

    expect(
      screen.getByText('비교할 수 있는 과거 제3자배정 유상증자 공시가 29건뿐이에요.'),
    ).toBeInTheDocument();
    expect(screen.getAllByRole('radio')).toHaveLength(4);
    expect(screen.queryByText('평균')).not.toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();

    pick('5일 뒤');
    expect(figures()).toEqual(['+1.5%', '−0.8%', '45%']);
    expect(screen.queryByText(/건뿐이에요/)).not.toBeInTheDocument();
  });

  it('배정 방식을 하나로 정할 수 없으면 비교할 통계가 없는 이유를 보인다', () => {
    open({ reason: 'MIXED', windows: [] }, '유상증자');

    expect(heading()).toHaveTextContent(/^과거 통계가 없어요$/);
    expect(screen.getByText('배정 방식을 하나로 정할 수 없는 유상증자예요.')).toBeInTheDocument();
    expect(
      screen.getByText('통계는 배정 방식마다 따로 모으고 있어, 이 공시와 비교할 통계가 없어요.'),
    ).toBeInTheDocument();
    expectNoStats();
  });

  it('원문을 읽지 못했으면 과거 공시를 고르지 못했다고 보인다', () => {
    open({ reason: 'UNREAD', windows: [] }, '유상증자');

    expect(heading()).toHaveTextContent(/^과거 통계가 없어요$/);
    expect(
      screen.getByText('공시 내용을 정확히 읽지 못해, 비교할 과거 공시를 고르지 못했어요.'),
    ).toBeInTheDocument();
    expectNoStats();
  });

  it('통계를 불러오지 못했으면 다시 확인해 달라고 보인다', () => {
    open(null);

    expect(heading()).toHaveTextContent(/^과거 통계를 불러오지 못했어요$/);
    expect(screen.getByText('잠시 뒤 다시 확인해 주세요.')).toBeInTheDocument();
    expectNoStats();
  });
});

describe('REQ-DIS-15 통계 고지', () => {
  it('API가 준 통계 고지를 통계와 함께 보인다 (REQ-DIS-07)', () => {
    open();

    expect(screen.getByText(NOTICE)).toBeInTheDocument();
  });

  it.each([undefined, null, ''])('통계 고지가 %j이면 통계 구역을 그리지 않는다', (notice) => {
    const { container } = render(<StatSection typeName={TYPE} stats={STATS} notice={notice} />);

    expect(container).toBeEmptyDOMElement();
  });
});
