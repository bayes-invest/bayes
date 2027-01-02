// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { distanceToReveal, slideStrip } from './strip-scroll';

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

describe('REQ-WEB-36 유형 탭 줄 밀기', () => {
  beforeEach(() =>
    vi.useFakeTimers({ toFake: ['performance', 'requestAnimationFrame', 'cancelAnimationFrame'] }),
  );
  afterEach(() => vi.useRealTimers());

  it('정한 시간 동안 이어서 밀고 정확한 자리에서 멈춘다', () => {
    const moving = { scrollLeft: 40 };
    slideStrip(moving, 100, 280);

    vi.advanceTimersByTime(140);
    expect(moving.scrollLeft).toBeGreaterThan(60);
    expect(moving.scrollLeft).toBeLessThan(120);

    vi.advanceTimersByTime(200);
    expect(moving.scrollLeft).toBe(140);
  });

  it('도중에 멈추면 그 자리에 선다', () => {
    const moving = { scrollLeft: 0 };
    const stop = slideStrip(moving, 100, 280);
    vi.advanceTimersByTime(140);
    const stopped = moving.scrollLeft;

    stop();
    vi.advanceTimersByTime(300);

    expect(moving.scrollLeft).toBe(stopped);
  });

  it.each([0, NaN])('시간이 %s이면 바로 옮긴다', (duration) => {
    const moving = { scrollLeft: 10 };
    slideStrip(moving, -10, duration);

    expect(moving.scrollLeft).toBe(0);
  });
});
