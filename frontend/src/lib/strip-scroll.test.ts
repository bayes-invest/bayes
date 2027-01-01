import { describe, expect, it } from 'vitest';
import { distanceToReveal } from './strip-scroll';

const strip = { left: 0, right: 390 };

describe('REQ-WEB-36 고른 유형 탭 보이기', () => {
  it.each([
    ['다 보이면 움직이지 않는다', { left: 100, right: 200 }, 0],
    ['오른쪽 여백에 딱 맞으면 움직이지 않는다', { left: 300, right: 372 }, 0],
    ['오른쪽으로 1px 넘치면 그만큼 넘긴다', { left: 300, right: 373 }, 1],
    ['왼쪽으로 잘리면 되돌린다', { left: -40, right: 60 }, -58],
    ['줄보다 넓으면 앞부분을 보인다', { left: 100, right: 600 }, 82],
  ])('%s', (_, tab, expected) => {
    expect(distanceToReveal(tab, strip, 18)).toBe(expected);
  });
});
