export type BarScale = { low: number; high: number };

/** 모든 값과 0을 담는 눈금 */
export function barScale(values: number[]): BarScale {
  return { low: Math.min(0, ...values), high: Math.max(0, ...values) };
}

/** 0에서 시작하는 막대의 왼쪽 끝과 길이. 눈금 전체가 1이다 */
export function barOf(value: number, { low, high }: BarScale): { start: number; length: number } {
  const span = high - low || 1;
  return { start: (Math.min(0, value) - low) / span, length: Math.abs(value) / span };
}
