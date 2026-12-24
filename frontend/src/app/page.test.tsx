// @vitest-environment jsdom
import { render, screen } from '@testing-library/react';
import { renderToString } from 'react-dom/server';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { mockClosures } from '@/mocks/closures';
import HomePage from './page';

vi.mock('next/server', () => ({ connection: async () => {} }));
vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh: vi.fn() }) }));

const DISCLAIMER = '[DISCLAIMER_SHORT]';

function respond(items: object[], disclaimer = DISCLAIMER) {
  return Response.json({
    data: { date: '2026-12-23', dateText: '2026년 12월 23일', items },
    meta: { asOf: '2026-12-23T09:12:00+09:00', disclaimer },
  });
}

function noClosures() {
  return Response.json({ data: null, meta: { asOf: '', disclaimer: DISCLAIMER } });
}

const ITEM = {
  rceptNo: '20261223000001',
  corpName: '가나전자',
  typeLabel: '유상증자',
  marketText: '코스닥',
  correction: true,
  seenAtText: '09:12',
};

const fetchMock = vi.fn<typeof fetch>();

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
  vi.spyOn(console, 'error').mockImplementation(() => {});
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  fetchMock.mockReset();
});

describe('REQ-WEB-29, REQ-WEB-30 주요 공시 화면', () => {
  it('서버에서 읽은 공시를 DART 원문 링크로 보인다', async () => {
    fetchMock.mockImplementation(async () => respond([ITEM]));

    render(await HomePage());

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('주요 공시');
    expect(screen.getByText('2026년 12월 23일')).toBeInTheDocument();
    const link = screen.getByRole('link', { name: /가나전자/ });
    expect(link).toHaveTextContent('가나전자 [정정] 유상증자 코스닥');
    expect(screen.getByText('09:12')).toBeInTheDocument();
    expect(link).toHaveAttribute(
      'href',
      'https://dart.fss.or.kr/dsaf001/main.do?rcpNo=20261223000001',
    );
  });

  it('서버는 서울 날짜로 중요 공시를 30초 캐시로 부른다', async () => {
    vi.useFakeTimers({ now: new Date('2026-12-22T15:00:00Z'), toFake: ['Date'] });
    fetchMock.mockImplementation(async (url) =>
      String(url).includes('/api/closures') ? noClosures() : respond([]),
    );

    await HomePage();
    vi.useRealTimers();

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('http://localhost:8080/api/disclosures?important=true&date=2026-12-23');
    expect(init).toMatchObject({ next: { revalidate: 30 } });
  });

  it('정정이 아니면 정정 표시가 없다', async () => {
    fetchMock.mockImplementation(async () => respond([{ ...ITEM, correction: false }]));

    render(await HomePage());

    expect(screen.queryByText(/정정/)).not.toBeInTheDocument();
  });

  it('공시가 없으면 없다고 알린다', async () => {
    fetchMock.mockImplementation(async (url) =>
      String(url).includes('/api/closures') ? noClosures() : respond([]),
    );

    render(await HomePage());

    expect(screen.getByText('오늘 올라온 주요 공시가 아직 없어요')).toBeInTheDocument();
  });

  it.each([
    ['오류 응답', async () => new Response(null, { status: 500 })],
    ['연결 실패', async () => Promise.reject(new TypeError('fetch failed'))],
  ])('%s이면 불러오지 못했다고 알린다', async (_, answer) => {
    fetchMock.mockImplementation(answer);

    render(await HomePage());

    expect(
      screen.getByText('공시 목록을 불러오지 못했어요. 잠시 뒤 다시 확인해 주세요'),
    ).toBeInTheDocument();
    expect(screen.queryByText('오늘 올라온 주요 공시가 아직 없어요')).not.toBeInTheDocument();
  });
});

describe('REQ-WEB-29, REQ-WEB-38 공시가 없는 날의 첫 화면', () => {
  it('서버가 그린 HTML에 이유가 들어 있고 휴장일은 5분 캐시로 부른다', async () => {
    fetchMock.mockImplementation(async (url) =>
      String(url).includes('/api/closures')
        ? Response.json({ data: mockClosures('2026-09-24'), meta: { asOf: '', disclaimer: '' } })
        : Response.json({
            data: { date: '2026-09-24', dateText: '2026년 9월 24일', items: [] },
            meta: { asOf: '', disclaimer: DISCLAIMER },
          }),
    );

    expect(renderToString(await HomePage())).toContain('추석 연휴');

    const [url, init] = fetchMock.mock.calls[1];
    expect(url).toBe('http://localhost:8080/api/closures?date=2026-09-24');
    expect(init).toMatchObject({ next: { revalidate: 300 } });
  });

  it('공시가 있으면 휴장일을 부르지 않는다', async () => {
    fetchMock.mockImplementation(async () => respond([ITEM]));

    await HomePage();

    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});

describe('REQ-DIS-15 면책 푸터', () => {
  it('API가 준 면책만 보인다', async () => {
    fetchMock.mockImplementation(async () => respond([ITEM]));

    render(await HomePage());

    expect(screen.getByRole('contentinfo')).toHaveTextContent(DISCLAIMER);
  });

  it('면책을 받지 못하면 문장을 만들어 넣지 않는다', async () => {
    fetchMock.mockImplementation(async () => new Response(null, { status: 500 }));

    render(await HomePage());

    expect(screen.queryByRole('contentinfo')).not.toBeInTheDocument();
  });
});
