// @vitest-environment jsdom
import { render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { DisclosureDetail } from '@/lib/disclosure-detail';
import DisclosurePage, { generateMetadata } from './page';

const RCEPT_NO = '20260105000123';
const DETAIL: DisclosureDetail = {
  rceptNo: RCEPT_NO,
  corpName: '가나전자',
  marketText: '코스닥',
  typeName: '제3자배정 유상증자',
  correction: false,
  filedAtText: '2026년 1월 5일 09:12',
  facts: [
    { label: '조달 금액', value: 30_000_000_000, text: '300억 원', key: true },
    { label: '자금 목적', value: null, text: '시설 자금, 운영 자금', key: false },
  ],
  stats: { reason: 'UNREAD', windows: [] },
  statNotice: '[STAT_NOTICE]',
};

const fetchMock = vi.fn<typeof fetch>();
const respond = (detail: Partial<DisclosureDetail> = {}, disclaimer = '[DISCLAIMER_SHORT]') =>
  fetchMock.mockImplementation(async () =>
    Response.json({
      data: { ...DETAIL, ...detail },
      meta: { asOf: '', disclaimer },
    }),
  );
const props = (rceptNo = RCEPT_NO) => ({ params: Promise.resolve({ rceptNo }) });
const open = async () => render(await DisclosurePage(props()));

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
  fetchMock.mockReset();
});

describe('REQ-WEB-04 공시 상세 화면', () => {
  it('회사, 시장, 유형, 시각과 핵심 숫자를 보이고 5분 캐시로 부른다', async () => {
    respond();
    await open();

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('가나전자');
    for (const text of ['코스닥', '제3자배정 유상증자', '2026년 1월 5일 09:12', '300억 원']) {
      expect(screen.getByText(text)).toBeInTheDocument();
    }
    expect(screen.getByText('시설 자금, 운영 자금')).toBeInTheDocument();
    expect(screen.getByText('유상증자가 뭐예요?')).toBeInTheDocument();
    expect(screen.getByRole('contentinfo')).toHaveTextContent('[DISCLAIMER_SHORT]');
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`http://localhost:8080/api/disclosures/${RCEPT_NO}`);
    expect(init).toMatchObject({ next: { revalidate: 300 } });
  });

  it('API가 주지 않은 항목은 자리를 만들지 않는다', async () => {
    respond({ facts: DETAIL.facts.slice(0, 1) });
    await open();

    expect(screen.getAllByRole('term')).toHaveLength(1);
    expect(screen.queryByText('시가총액 대비')).not.toBeInTheDocument();
  });

  it('핵심 숫자가 모두 없으면 읽지 못했다고 보인다', async () => {
    respond({ facts: [] });
    await open();

    expect(
      screen.getByText('이 공시의 금액과 조건을 읽지 못했어요. 원문에는 나와 있어요.'),
    ).toBeInTheDocument();
  });

  it('정정 공시만 정정 표시를 보인다', async () => {
    respond();
    const { unmount } = await open();
    expect(screen.queryByText('정정 공시')).not.toBeInTheDocument();
    unmount();

    respond({ correction: true });
    await open();
    expect(screen.getByText('정정 공시')).toBeInTheDocument();
  });

  it('DART 원문으로 가는 링크가 있다', async () => {
    respond();
    await open();

    expect(screen.getByRole('link', { name: 'DART에서 원문 보기' })).toHaveAttribute(
      'href',
      `https://dart.fss.or.kr/dsaf001/main.do?rcpNo=${RCEPT_NO}`,
    );
  });

  it('통계 고지가 없으면 통계 구역만 그리지 않는다 (REQ-DIS-15)', async () => {
    respond({ statNotice: null });
    await open();

    expect(screen.getByRole('heading', { level: 1 })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { level: 2 })).not.toBeInTheDocument();
  });

  it('면책이 비면 통계 구역만 그리지 않는다 (REQ-DIS-15)', async () => {
    respond({}, '');
    await open();

    expect(screen.getByRole('heading', { level: 1 })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { level: 2 })).not.toBeInTheDocument();
  });
});

describe('REQ-WEB-12 접수번호', () => {
  it.each(['2026010500012', '202601050001234', '2026010500012a', '../api/closures'])(
    '14자리 숫자가 아닌 %s는 API를 부르지 않고 404다',
    async (rceptNo) => {
      await expect(DisclosurePage(props(rceptNo))).rejects.toThrow('NEXT_HTTP_ERROR_FALLBACK;404');
      expect(fetchMock).not.toHaveBeenCalled();
    },
  );

  it('없는 공시면 404다', async () => {
    fetchMock.mockImplementation(async () => new Response(null, { status: 404 }));

    await expect(DisclosurePage(props())).rejects.toThrow('NEXT_HTTP_ERROR_FALLBACK;404');
  });
});

describe('REQ-WEB-19 제목과 설명', () => {
  it('제목은 회사명과 유형, 설명은 핵심 숫자 한 줄이다', async () => {
    respond();

    expect(await generateMetadata(props())).toEqual({
      title: '가나전자 제3자배정 유상증자 공시 요약',
      description: '조달 금액 300억 원, 자금 목적 시설 자금, 운영 자금',
    });
  });
});
