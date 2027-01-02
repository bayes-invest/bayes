// @vitest-environment jsdom
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { DisclosureListView } from '@/lib/disclosures';
import { mockClosures } from '@/mocks/closures';
import { DisclosureFeed } from './disclosure-feed';

const NOT_YET = '오늘 올라온 주요 공시가 아직 없어요';
const CLOSED = '오늘은 공시가 올라오지 않는 날이에요';

const fetchMock = vi.fn<typeof fetch>();
const pass = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

function empty(date: string): DisclosureListView {
  return { date, dateText: date, items: [] };
}

function serve(list: DisclosureListView, closures: (date: string) => unknown = mockClosures) {
  fetchMock.mockImplementation(async (input) => {
    const url = new URL(String(input), 'http://localhost');
    const data =
      url.pathname === '/api/closures' ? closures(url.searchParams.get('date') ?? '') : list;
    return Response.json({ data, meta: { asOf: '', disclaimer: '' } });
  });
}

async function open(date: string) {
  serve(empty(date));
  render(<DisclosureFeed initial={empty(date)} initialClosures={mockClosures(date)} />);
  await pass(0);
}

const closureCalls = () =>
  fetchMock.mock.calls.filter(([url]) => String(url).startsWith('/api/closures'));

const press = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const legend = () =>
  within(screen.getAllByRole('list')[0])
    .getAllByRole('listitem')
    .map((item) => item.textContent);

beforeEach(() => {
  vi.useFakeTimers();
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  fetchMock.mockReset();
});

describe('REQ-WEB-38 공시가 없는 날', () => {
  it('공휴일이면 휴일 이름과 다음 접수일을 보인다', async () => {
    await open('2026-09-24');

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent(CLOSED);
    expect(screen.getAllByText('추석 연휴')).toHaveLength(1);
    expect(screen.getByRole('definition')).toHaveTextContent('9월 28일 (월)');
  });

  it('주말이면 요일을 이유로 보인다', async () => {
    await open('2026-10-10');

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent(CLOSED);
    expect(screen.getByText('토요일')).toBeInTheDocument();
  });

  it('평일이면 이유와 다음 접수일을 말하지 않는다', async () => {
    await open('2026-10-12');

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent(NOT_YET);
    expect(screen.queryByText('다음 접수일')).not.toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 3 })).toHaveTextContent('다가오는 휴장일');
  });

  it('다가오는 휴장일에서 시장만 쉬는 날과 해가 바뀌는 날을 알린다', async () => {
    await open('2026-12-25');

    const rows = within(screen.getAllByRole('list')[1]).getAllByRole('listitem');
    expect(rows).toHaveLength(5);
    expect(rows[0]).toHaveTextContent('12월 31일 (목)연말 휴장주식시장만 쉬고 공시는 올라와요');
    expect(rows[1]).toHaveTextContent('1월 1일 (금)2027년새해 첫날');
    expect(rows[2]).not.toHaveTextContent('2027년');
  });

  it('달력에서 오늘과 휴장일을 낭독기에도 알린다', async () => {
    await open('2026-09-24');

    const cells = screen.getAllByRole('cell').map((cell) => cell.textContent);
    expect(cells.slice(0, 3)).toEqual(['', '', '1']);
    expect(cells.filter((cell) => cell.includes('휴장일'))).toEqual(['24 휴장일', '25 휴장일']);
    expect(document.querySelector('[aria-current=date]')).toHaveTextContent('24');
  });

  it('달을 넘기면 그 달과 휴장일 이름을 보이고, 이유와 다가오는 휴장일은 그대로다', async () => {
    await open('2026-09-24');
    expect(screen.getByText('2026년 9월')).toBeInTheDocument();
    expect(legend()).toEqual(['오늘', '25일 추석']);
    expect(screen.queryByRole('button', { name: '오늘' })).not.toBeInTheDocument();
    const upcoming = screen.getAllByRole('list')[1].textContent;

    press('다음 달');

    expect(screen.getByText('2026년 10월')).toBeInTheDocument();
    expect(legend()).toEqual(['5일 개천절 대체공휴일', '9일 한글날']);
    expect(document.querySelector('[aria-current=date]')).toBeNull();
    expect(screen.getByText('추석 연휴')).toBeInTheDocument();
    expect(screen.getAllByRole('list')[1].textContent).toBe(upcoming);

    press('다음 달');
    expect(legend()).toEqual(['휴장일이 없는 달이에요']);

    press('오늘');
    expect(screen.getByText('2026년 9월')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '이전 달' })).toHaveFocus();
    expect(closureCalls()).toHaveLength(0);
  });

  it.each([
    ['2026-02-16', '2026년 2월', 4],
    ['2026-09-24', '2026년 9월', 5],
    ['2026-08-17', '2026년 8월', 6],
  ])('%s: %s(%i주)에도 6주 자리를 둔다', async (date, monthText) => {
    await open(date);

    expect(screen.getByText(monthText)).toBeInTheDocument();
    expect(screen.getByRole('table').querySelectorAll('tbody tr')).toHaveLength(6);
  });

  it('올해 1월과 다음 해 12월에서 멈춘다', async () => {
    await open('2026-09-24');

    for (let i = 0; i < 9; i++) press('이전 달');
    expect(screen.getByText('2026년 1월')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '이전 달' })).toHaveAttribute(
      'aria-disabled',
      'true',
    );

    for (let i = 0; i < 24; i++) press('다음 달');
    expect(screen.getByText('2027년 12월')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '다음 달' })).toHaveAttribute(
      'aria-disabled',
      'true',
    );
    expect(screen.getByRole('button', { name: '이전 달' })).toHaveAttribute(
      'aria-disabled',
      'false',
    );
  });

  it('오늘이 연말 휴장일이면 이유로 쓰지 않고 달력 아래에 이름을 쓴다', async () => {
    await open('2026-12-31');

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent(NOT_YET);
    expect(legend()).toEqual([
      '오늘',
      '25일 성탄절',
      '31일 연말 휴장 (주식시장만 쉬고 공시는 올라와요)',
    ]);
  });

  it('달을 넘겨 둔 채 자정이 지나면 새 날의 달로 돌아간다', async () => {
    await open('2026-10-31');
    press('이전 달');

    serve(empty('2026-11-01'));
    await pass(30_000);

    expect(screen.getByText('2026년 11월')).toBeInTheDocument();
    expect(legend()).toEqual(['오늘']);
  });

  it('휴일 자료가 없으면 안내 한 줄만 보인다', async () => {
    serve(empty('2026-09-24'), () => null);
    render(<DisclosureFeed initial={empty('2026-09-24')} />);
    await pass(60_000);

    expect(screen.getByText(NOT_YET)).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
    expect(closureCalls()).toHaveLength(1);
  });

  it('휴장일을 받지 못하면 30초 뒤 다시 불러 보인다', async () => {
    serve(empty('2026-09-24'), () => {
      throw new TypeError('fetch failed');
    });
    render(<DisclosureFeed initial={empty('2026-09-24')} />);
    await pass(29_999);
    expect(screen.getByText(NOT_YET)).toBeInTheDocument();
    expect(closureCalls()).toHaveLength(1);

    serve(empty('2026-09-24'));
    await pass(1);

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent(CLOSED);
    await pass(60_000);
    expect(closureCalls()).toHaveLength(2);
  });

  it('공시가 들어오면 목록으로 바뀐다', async () => {
    await open('2026-10-12');
    serve({
      ...empty('2026-10-12'),
      items: [
        {
          rceptNo: '1',
          corpName: '가나전자',
          typeLabel: '유상증자',
          marketText: '코스닥',
          correction: false,
          seenAtText: '09:12',
        },
      ],
    });
    await pass(30_000);

    expect(screen.getByRole('link', { name: /가나전자/ })).toBeInTheDocument();
    expect(screen.queryByText(NOT_YET)).not.toBeInTheDocument();
  });

  it('자정이 지나면 새 날의 이유로 바꾼다', async () => {
    await open('2026-10-09');
    expect(closureCalls()).toHaveLength(0);

    serve(empty('2026-10-10'));
    await pass(30_000);

    expect(screen.getByText('토요일')).toBeInTheDocument();
    expect(closureCalls().map(([url]) => url)).toEqual(['/api/closures?date=2026-10-10']);
  });
});
