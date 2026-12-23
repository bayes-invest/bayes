// @vitest-environment jsdom
import { act, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { DisclosureListView } from '@/lib/disclosures';
import { DisclosureFeed } from './disclosure-feed';

const fetchMock = vi.fn<typeof fetch>();
let visibility: DocumentVisibilityState;

function list(...corpNames: string[]): DisclosureListView {
  const items = corpNames.map((corpName) => ({
    rceptNo: corpName,
    corpName,
    typeLabel: '유상증자',
    marketText: '코스닥',
    correction: false,
    seenAtText: '09:12',
  }));
  return { date: '2026-12-23', dateText: '2026년 12월 23일', items };
}

function serve(data: DisclosureListView) {
  fetchMock.mockImplementation(async () =>
    Response.json({ data, meta: { asOf: '', disclaimer: '' } }),
  );
}

const shown = () => screen.queryAllByRole('link').map((link) => link.textContent?.slice(0, 2));
const pass = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

async function changeVisibility(state: DocumentVisibilityState) {
  visibility = state;
  await act(async () => {
    document.dispatchEvent(new Event('visibilitychange'));
  });
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.stubGlobal('fetch', fetchMock);
  visibility = 'visible';
  vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  fetchMock.mockReset();
});

describe('REQ-WEB-30 30초마다 새 공시 추가', () => {
  it('30초가 되면 같은 출처 API를 다시 불러 새 공시를 위에 더한다', async () => {
    serve(list('가나'));
    render(<DisclosureFeed initial={list('가나')} />);
    await pass(0);
    expect(shown()).toEqual(['가나']);

    serve(list('다라', '가나'));
    await pass(29_999);
    expect(shown()).toEqual(['가나']);
    await pass(1);

    expect(shown()).toEqual(['다라', '가나']);
    expect(fetchMock.mock.lastCall?.[0]).toBe('/api/disclosures?important=true');
  });

  it('탭이 가려진 동안은 부르지 않고 다시 보이면 바로 부른다', async () => {
    serve(list('가나'));
    render(<DisclosureFeed initial={list('가나')} />);
    await pass(0);
    const before = fetchMock.mock.calls.length;

    await changeVisibility('hidden');
    await pass(120_000);
    expect(fetchMock).toHaveBeenCalledTimes(before);

    await changeVisibility('visible');
    expect(fetchMock).toHaveBeenCalledTimes(before + 1);
  });

  it('갱신에 실패해도 보이던 목록을 두고 다음 차례에 다시 부른다', async () => {
    fetchMock.mockRejectedValue(new TypeError('fetch failed'));
    render(<DisclosureFeed initial={list('가나')} />);
    await pass(30_000);
    expect(shown()).toEqual(['가나']);

    serve(list('다라', '가나'));
    await pass(30_000);
    expect(shown()).toEqual(['다라', '가나']);
  });

  it('자정이 지나면 날짜와 목록을 새 날로 바꾼다', async () => {
    serve({ date: '2026-12-24', dateText: '2026년 12월 24일', items: [] });
    render(<DisclosureFeed initial={list('가나')} />);
    await pass(0);

    expect(screen.getByText('2026년 12월 24일')).toBeInTheDocument();
    expect(screen.getByText('오늘 올라온 중요 공시가 아직 없습니다')).toBeInTheDocument();
  });

  it('화면을 떠나면 더 부르지 않는다', async () => {
    serve(list('가나'));
    const { unmount } = render(<DisclosureFeed initial={list('가나')} />);
    await pass(0);
    const before = fetchMock.mock.calls.length;

    unmount();
    await vi.advanceTimersByTimeAsync(60_000);

    expect(fetchMock).toHaveBeenCalledTimes(before);
  });
});
