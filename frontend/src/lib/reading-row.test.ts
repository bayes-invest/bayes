import { describe, expect, it } from 'vitest';
import { firstReadableRow } from './reading-row';

describe('REQ-WEB-30 아래를 읽는 중에 새 공시가 와도 읽던 줄 유지', () => {
  it('가려진 높이와 같은 자리에 있는 줄은 보이는 줄이다', () => {
    expect(firstReadableRow([-24, 76, 164], 76)).toBe(1);
  });

  it('가려진 높이보다 1px 위에 있는 줄은 가려진 줄이다', () => {
    expect(firstReadableRow([-24, 75, 163], 76)).toBe(2);
  });

  it('고정된 줄이 없으면 화면 맨 위를 기준으로 삼는다', () => {
    expect(firstReadableRow([-1, 0, 88], 0)).toBe(1);
  });

  it('첫 줄이 보이면 맨 위를 보고 있으므로 읽던 줄이 없다', () => {
    expect(firstReadableRow([76, 164], 76)).toBeNull();
  });

  it('모든 줄이 가려졌거나 줄이 없으면 읽던 줄이 없다', () => {
    expect(firstReadableRow([-100, -12], 76)).toBeNull();
    expect(firstReadableRow([], 76)).toBeNull();
  });
});
