// @vitest-environment jsdom
import { act, renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { statListHref } from './stat-list';
import { useStatChoice } from './use-stat-choice';

let query = '';
vi.mock('next/navigation', () => ({ useSearchParams: () => new URLSearchParams(query) }));

const open = () => renderHook(() => useStatChoice(statListHref));

beforeEach(() => {
  query = '';
  window.history.replaceState(null, '', '/stats');
});

describe('REQ-WEB-05 고른 시장과 기간', () => {
  it('고르면 주소에도 적는다', () => {
    const { result } = open();

    act(() => result.current[1]({ market: 'KOSPI' }));
    act(() => result.current[1]({ win: 20 }));

    expect(result.current[0]).toEqual({ market: 'KOSPI', win: 20 });
    expect(window.location.search).toBe('?market=KOSPI&win=20');
  });

  it('메뉴를 눌러 주소가 처음으로 돌아가면 고른 값도 돌아간다', () => {
    query = 'market=KOSPI&win=20';
    const { result, rerender } = open();
    expect(result.current[0]).toEqual({ market: 'KOSPI', win: 20 });

    query = '';
    rerender();

    expect(result.current[0]).toEqual({ market: 'ALL', win: 5 });
  });
});
