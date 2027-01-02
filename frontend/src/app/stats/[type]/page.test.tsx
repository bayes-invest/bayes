// @vitest-environment jsdom
import { render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { StatWindow } from '@/lib/disclosure-detail';
import type { StatMarket, TypeStats } from '@/lib/stat-list';
import StatTypePage, { generateMetadata } from './page';

vi.mock('next/server', () => ({ connection: async () => {} }));
vi.mock('next/navigation', () => ({
  useRouter: () => ({ refresh: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
  redirect: (url: string) => {
    throw new Error(`redirect ${url}`);
  },
}));
const PERIOD_TEXT = '2021년~2025년';
const WINDOWS: StatWindow[] = [0, 1, 5, 20];
const market = (name: StatMarket) => ({
  market: name,
  windows: WINDOWS.map((win) => ({
    win,
    sampleText: '124건',
    allMarketBasis: false,
    mean: 0.01,
    meanText: '+1.0%',
    median: -0.01,
    medianText: '−1.0%',
  })),
});
const TYPES: TypeStats[] = [
  {
    type: 'RIGHTS_ISSUE',
    sub: 'PUBLIC',
    name: '일반공모 유상증자',
    periodText: PERIOD_TEXT,
    markets: [market('ALL'), market('KOSPI'), market('KOSDAQ')],
  },
  {
    type: 'BONUS_ISSUE',
    sub: null,
    name: '무상증자',
    periodText: PERIOD_TEXT,
    markets: [market('ALL'), market('KOSPI'), market('KOSDAQ')],
  },
];

const fetchMock = vi.fn<typeof fetch>();
const respond = ({
  types = TYPES,
  statNotice = '[STAT_NOTICE]',
  disclaimer = '[DISCLAIMER_SHORT]',
} = {}) =>
  fetchMock.mockImplementation(async () =>
    Response.json({
      data: { periodText: types.length ? PERIOD_TEXT : null, types, statNotice },
      meta: { asOf: '', disclaimer },
    }),
  );
const props = (type: string, sub?: string) => ({
  params: Promise.resolve({ type }),
  searchParams: Promise.resolve({ sub }),
});
const open = async (type: string, sub?: string) => render(await StatTypePage(props(type, sub)));

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
  vi.stubGlobal('matchMedia', () => ({
    matches: false,
    addEventListener: () => {},
    removeEventListener: () => {},
  }));
  vi.spyOn(console, 'error').mockImplementation(() => {});
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  fetchMock.mockReset();
});

describe('REQ-WEB-41 유형별 통계 화면', () => {
  it('세부 유형의 이름, 표본 기간, 도움말, 계산 방법, 출처, 고지를 보인다', async () => {
    respond();
    await open('RIGHTS_ISSUE', 'PUBLIC');

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('일반공모 유상증자');
    expect(screen.getByText(/2021년~2025년 공시를 모았어요/)).toBeInTheDocument();
    expect(screen.getByText('유상증자가 뭐예요?')).toBeInTheDocument();
    expect(screen.getByRole('table', { name: '기간별 평균과 중앙값' })).toBeInTheDocument();
    expect(screen.getAllByText('계산 방법과 한계').length).toBeGreaterThan(0);
    expect(screen.getByRole('link', { name: '주식시세정보' })).toBeInTheDocument();
    expect(screen.getByText('[STAT_NOTICE]')).toBeInTheDocument();
    expect(screen.getByRole('contentinfo')).toHaveTextContent('[DISCLAIMER_SHORT]');
  });

  it('탭 이름에 유형을 적는다', async () => {
    respond();

    expect(await generateMetadata(props('BONUS_ISSUE'))).toEqual({
      title: '무상증자 통계 - Bayes',
    });
  });

  it.each([
    ['NOPE', undefined],
    ['RIGHTS_ISSUE', undefined],
    ['BONUS_ISSUE', 'PUBLIC'],
  ])('보일 수 없는 유형(%s, %s)이면 통계 화면으로 보낸다', async (type, sub) => {
    respond();

    await expect(open(type, sub)).rejects.toThrow('redirect /stats');
  });

  it('통계를 불러오지 못하면 보내지 않고 그렇다고 알린다', async () => {
    fetchMock.mockImplementation(async () => new Response(null, { status: 500 }));
    await open('BONUS_ISSUE');

    expect(screen.getByText('과거 통계를 불러오지 못했어요')).toBeInTheDocument();
    expect(screen.queryByText('+1.0%')).not.toBeInTheDocument();
  });
});
