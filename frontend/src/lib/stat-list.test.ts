import { describe, expect, it } from 'vitest';
import { choiceOf, statHref, statListHref } from './stat-list';

describe('REQ-WEB-05 고른 시장과 기간의 주소', () => {
  it('주소에 없거나 모르는 값이면 전체와 5일 뒤다', () => {
    const initial = { market: 'ALL', win: 5 };

    expect(choiceOf(new URLSearchParams())).toEqual(initial);
    expect(choiceOf(new URLSearchParams('market=NYSE&win=3'))).toEqual(initial);
  });

  it('당일(0)도 주소에서 읽는다', () => {
    expect(choiceOf(new URLSearchParams('market=KOSPI&win=0'))).toEqual({
      market: 'KOSPI',
      win: 0,
    });
  });

  it('기본값은 적지 않고, 바꾼 값과 세부 유형만 적는다', () => {
    const type = { type: 'RIGHTS_ISSUE', sub: 'PUBLIC' };

    expect(statListHref({ market: 'ALL', win: 5 })).toBe('/stats');
    expect(statHref(type, { market: 'ALL', win: 5 })).toBe('/stats/RIGHTS_ISSUE?sub=PUBLIC');
    expect(statHref(type, { market: 'KOSDAQ', win: 0 })).toBe(
      '/stats/RIGHTS_ISSUE?sub=PUBLIC&market=KOSDAQ&win=0',
    );
  });
});
