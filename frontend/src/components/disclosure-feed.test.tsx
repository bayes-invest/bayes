// @vitest-environment jsdom
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { DisclosureItem, DisclosureListView } from '@/lib/disclosures';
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
  fetchMock.mockImplementation(async (url) =>
    Response.json({
      data: String(url).startsWith('/api/closures') ? null : data,
      meta: { asOf: '', disclaimer: '' },
    }),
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
    expect(screen.getByText('오늘 올라온 주요 공시가 아직 없어요')).toBeInTheDocument();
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

function typedList(
  date: string,
  ...rows: [rceptNo: string, typeLabel: string, seenAtText: string][]
): DisclosureListView {
  const items = rows.map(([rceptNo, typeLabel, seenAtText]): DisclosureItem => ({
    rceptNo,
    corpName: `회사${rceptNo}`,
    typeLabel,
    marketText: '코스피',
    correction: false,
    seenAtText,
  }));
  return { date, dateText: date, items };
}

const TODAY = typedList(
  '2026-12-23',
  ['4', '무상증자', '15:47'],
  ['3', '유상증자', '15:31'],
  ['2', '유상증자', '09:12'],
  ['1', '주식 소각', '08:41'],
);

const tabs = () =>
  within(screen.getByRole('group', { name: '공시 유형' }))
    .getAllByRole('button')
    .map((tab) => tab.textContent);
const press = (name: RegExp) => fireEvent.click(screen.getByRole('button', { name }));
const companies = () =>
  screen.queryAllByRole('link').map((link) => link.textContent?.match(/회사\d/)?.[0]);
const dots = (shown: boolean) =>
  screen.getByTestId('day-graph').querySelectorAll(`[data-shown="${shown}"]`).length;

describe('REQ-WEB-36 유형 탭', () => {
  it('전체와 유형별 건수를 보이고 고른 유형의 공시만 남긴다', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);
    expect(tabs()).toEqual(['전체 4', '유상증자 2', '무상증자 1', '주식 소각 1']);

    press(/유상증자/);
    expect(companies()).toEqual(['회사3', '회사2']);
    expect(screen.getByRole('button', { name: /유상증자/ })).toHaveAttribute(
      'aria-pressed',
      'true',
    );

    press(/전체/);
    expect(companies()).toHaveLength(4);
  });

  it('목록 중간에서 이미 고른 유형을 다시 눌러도 첫 공시로 올라간다', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);
    const scrollBy = vi.spyOn(window, 'scrollBy').mockImplementation(() => {});
    vi.spyOn(Element.prototype, 'getBoundingClientRect').mockReturnValue(
      new DOMRect(0, -100, 0, 0),
    );

    press(/전체/);

    expect(scrollBy).toHaveBeenCalledWith(0, -100);
  });

  it('새 공시로 건수가 바뀌어도 탭 순서를 지키고 새 유형은 끝에 붙인다', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);
    press(/유상증자/);

    const added = typedList(
      '2026-12-23',
      ['7', '전환사채 발행', '16:02'],
      ['6', '주식 소각', '16:01'],
      ['5', '주식 소각', '16:00'],
    );
    serve({ ...TODAY, items: [...added.items, ...TODAY.items] });
    await pass(30_000);

    expect(tabs()).toEqual([
      '전체 7',
      '유상증자 2',
      '무상증자 1',
      '주식 소각 3',
      '전환사채 발행 1',
    ]);
    expect(companies()).toEqual(['회사3', '회사2']);
  });

  it('날짜가 바뀌면 고른 유형을 풀고 새 날의 유형을 보인다', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);
    press(/유상증자/);

    serve(typedList('2026-12-24', ['8', '무상증자', '08:05']));
    await pass(30_000);

    expect(tabs()).toEqual(['전체 1', '무상증자 1']);
    expect(companies()).toEqual(['회사8']);
  });
});

describe('REQ-WEB-37 하루 그래프', () => {
  it('공시마다 점을 찍고 고른 유형의 점만 진하게 둔다', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);
    expect([dots(true), dots(false)]).toEqual([4, 0]);

    press(/유상증자/);
    expect([dots(true), dots(false)]).toEqual([2, 2]);
  });

  it('점이 무엇인지는 화면 낭독기에만 알린다 (REQ-WEB-16)', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);

    expect(screen.getByRole('figure')).toHaveTextContent('점 하나가 공시 1건이에요');
    expect(screen.getByText('점 하나가 공시 1건이에요')).toHaveClass('sr-only');
  });

  it('칸을 누르면 시간대와 고른 유형의 건수를 보이고 바깥을 누르면 닫는다', async () => {
    serve(TODAY);
    render(<DisclosureFeed initial={TODAY} />);
    await pass(0);
    const graph = screen.getByTestId('day-graph');
    vi.spyOn(graph, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 220, 112));

    // 08시부터 30분에 10px. 15:30 칸은 150~160px
    fireEvent(graph, new MouseEvent('pointerdown', { bubbles: true, clientX: 155 }));
    expect(screen.getByText(/15:30 - 16:00/)).toHaveTextContent('15:30 - 16:00 2건');

    press(/유상증자/);
    expect(screen.getByText(/15:30 - 16:00/)).toHaveTextContent('15:30 - 16:00 1건');

    fireEvent(document.body, new MouseEvent('pointerdown', { bubbles: true }));
    expect(screen.queryByText(/15:30 - 16:00/)).not.toBeInTheDocument();
  });
});
