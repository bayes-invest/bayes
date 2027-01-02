// @vitest-environment jsdom
import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { StatWindow } from '@/lib/disclosure-detail';
import type { StatMarket, TypeStats } from '@/lib/stat-list';
import StatsPage from './page';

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
const open = async () => render(await StatsPage());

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

describe('REQ-WEB-05 통계 화면', () => {
  it('표본 기간, 유형, 계산 방법, 출처, 고지를 보이고 1시간 캐시로 부른다', async () => {
    respond();
    await open();

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('통계');
    expect(
      screen.getByText('2021년~2025년 공시를 모았어요. 공시 전 마지막 종가와 비교했어요.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '무상증자' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: '계산 방법과 한계' })).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: '주식시세정보' }).length).toBeGreaterThan(0);
    expect(screen.getAllByText('[STAT_NOTICE]').length).toBeGreaterThan(0);
    expect(screen.getByRole('contentinfo')).toHaveTextContent('[DISCLAIMER_SHORT]');
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('http://localhost:8080/api/stats');
    expect(init).toMatchObject({ next: { revalidate: 3_600 } });
  });

  it('메뉴에서 지금 있는 곳은 통계다', async () => {
    respond();
    await open();

    const menu = screen.getByRole('navigation', { name: '메뉴' });
    expect(menu.querySelector('[aria-current]')).toHaveTextContent('통계');
    expect(screen.getByRole('link', { name: '오늘의 공시' })).toHaveAttribute('href', '/');
  });

  it('PC에서 통계를 다시 받아도 고른 유형이 남고 새 숫자를 보인다', async () => {
    vi.stubGlobal('matchMedia', () => ({
      matches: true,
      addEventListener: () => {},
      removeEventListener: () => {},
    }));
    respond();
    const { rerender } = await open();
    fireEvent.click(screen.getByRole('link', { name: '무상증자' }));

    respond({
      types: TYPES.map((type) => ({
        ...type,
        markets: type.markets.map((each) => ({
          ...each,
          windows: each.windows.map((window) => ({ ...window, meanText: '+9.9%' })),
        })),
      })),
    });
    rerender(await StatsPage());

    expect(screen.getByRole('link', { name: '무상증자' })).toHaveAttribute('aria-current', 'true');
    expect(screen.getByRole('region', { name: '무상증자' })).toHaveTextContent('+9.9%');
  });

  it('보일 유형이 없으면 없다고 알린다', async () => {
    respond({ types: [] });
    await open();

    expect(screen.getByText('과거 통계가 없어요')).toBeInTheDocument();
    expect(screen.queryByText(/불러오지 못했어요/)).not.toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('통계를 불러오지 못하면 그렇다고 알린다', async () => {
    fetchMock.mockImplementation(async () => new Response(null, { status: 500 }));
    await open();

    expect(screen.getByText('과거 통계를 불러오지 못했어요')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });
});

describe('REQ-DIS-15 면책과 통계 고지', () => {
  it.each([{ statNotice: '' }, { disclaimer: '' }])(
    '$statNotice$disclaimer 값이 비면 숫자를 보이지 않는다',
    async (missing) => {
      respond(missing);
      await open();

      expect(screen.getByText('과거 통계를 불러오지 못했어요')).toBeInTheDocument();
      expect(screen.queryByText('+1.0%')).not.toBeInTheDocument();
    },
  );
});
