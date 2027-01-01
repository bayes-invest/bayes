// @vitest-environment jsdom
import { render, screen, waitFor } from '@testing-library/react';
import { renderToString } from 'react-dom/server';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import DisclosureError from './error';
import NotFound from './not-found';

const RCEPT_NO = '20260105000123';
vi.mock('next/navigation', () => ({ useParams: () => ({ rceptNo: RCEPT_NO }) }));

const ITEM = {
  rceptNo: '20260105000035',
  corpName: '다라화학',
  typeLabel: '자기주식 취득',
  marketText: '코스피',
  correction: false,
  seenAtText: '17:31',
};
const fetchMock = vi.fn<typeof fetch>();
const respond = (items: unknown[]) =>
  fetchMock.mockImplementation(async () =>
    Response.json({
      data: { date: '2026-01-05', dateText: '2026년 1월 5일', items },
      meta: { asOf: '', disclaimer: '[DISCLAIMER_SHORT]' },
    }),
  );
const openNotFound = async () => {
  render(<NotFound />);
  await waitFor(() => expect(fetchMock).toHaveBeenCalledOnce());
};
const link = (name: string | RegExp) => screen.getByRole('link', { name });

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  fetchMock.mockReset();
});

describe('REQ-WEB-40 없는 공시', () => {
  it('오늘의 공시를 이어 보인다', async () => {
    respond([ITEM]);
    await openNotFound();

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('찾을 수 없는 공시예요');
    expect(await screen.findByRole('heading', { level: 2 })).toHaveTextContent('주요 공시');
    expect(fetchMock.mock.calls[0][0]).toBe('/api/disclosures?important=true');
    expect(screen.getByText('2026년 1월 5일')).toBeInTheDocument();
    expect(link(/다라화학/)).toHaveAttribute('href', `/d/${ITEM.rceptNo}`);
    expect(screen.queryByRole('link', { name: '주요 공시 보기' })).not.toBeInTheDocument();
    expect(screen.getByRole('contentinfo')).toHaveTextContent('[DISCLAIMER_SHORT]');
  });

  it('오늘 공시가 없으면 목록으로 가는 줄만 보인다', async () => {
    respond([]);
    await openNotFound();
    await screen.findByRole('contentinfo');

    expect(link('주요 공시 보기')).toHaveAttribute('href', '/');
    expect(screen.queryByRole('heading', { level: 2 })).not.toBeInTheDocument();
  });

  it('목록도 불러오지 못하면 목록으로 가는 줄만 보이고 면책은 비운다', async () => {
    fetchMock.mockRejectedValue(new Error('연결 실패'));
    await openNotFound();

    expect(link('주요 공시 보기')).toHaveAttribute('href', '/');
    expect(screen.queryByRole('contentinfo')).not.toBeInTheDocument();
  });
});

describe('REQ-WEB-04 정상 상세', () => {
  it('404 화면을 서버에서 미리 그려도 목록을 부르지 않는다', () => {
    expect(renderToString(<NotFound />)).toContain('찾을 수 없는 공시예요');
    expect(fetchMock).not.toHaveBeenCalled();
  });
});

describe('REQ-WEB-40 불러오기 실패', () => {
  it('원문과 목록으로 갈 수 있고 통계는 없다', () => {
    render(<DisclosureError />);

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('공시를 불러오지 못했어요');
    expect(screen.getByText('잠시 뒤 다시 확인해 주세요')).toBeInTheDocument();
    expect(link('DART에서 원문 보기')).toHaveAttribute(
      'href',
      `https://dart.fss.or.kr/dsaf001/main.do?rcpNo=${RCEPT_NO}`,
    );
    expect(link('주요 공시 보기')).toHaveAttribute('href', '/');
    expect(screen.queryByRole('heading', { level: 2 })).not.toBeInTheDocument();
  });
});
