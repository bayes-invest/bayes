import { describe, expect, it } from 'vitest';
import { barOf, barScale } from './bar-scale';

describe('REQ-WEB-41 기간 막대의 눈금', () => {
  it('가장 작은 값부터 가장 큰 값까지 담는다', () => {
    expect(barScale([0.05, -0.15, 0.1])).toEqual({ low: -0.15, high: 0.1 });
  });

  it('모두 올랐거나 모두 내렸어도 0을 담는다', () => {
    expect(barScale([0.02, 0.1])).toEqual({ low: 0, high: 0.1 });
    expect(barScale([-0.02, -0.1])).toEqual({ low: -0.1, high: 0 });
  });

  it('내린 값은 0의 왼쪽, 오른 값은 0의 오른쪽으로 뻗는다', () => {
    const scale = { low: -0.15, high: 0.05 };

    const fell = barOf(-0.05, scale);
    const rose = barOf(0.05, scale);

    expect(fell.start).toBeCloseTo(0.5);
    expect(fell.start + fell.length).toBeCloseTo(0.75);
    expect(rose.start).toBeCloseTo(0.75);
    expect(rose.length).toBeCloseTo(0.25);
  });

  it('크기가 같으면 방향이 달라도 길이가 같다', () => {
    const scale = { low: -0.15, high: 0.1 };

    expect(barOf(-0.03, scale).length).toBeCloseTo(barOf(0.03, scale).length);
  });

  it('0이면 길이가 없다', () => {
    expect(barOf(0, { low: -0.15, high: 0.05 }).length).toBe(0);
  });

  it('모든 값이 0이어도 길이를 계산한다', () => {
    expect(barOf(0, barScale([0, 0])).length).toBe(0);
  });
});
