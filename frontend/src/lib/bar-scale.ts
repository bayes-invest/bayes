export type BarScale = { low: number; high: number };

/** 모든 값과 0을 담는 눈금 */
export function barScale(values: number[]): BarScale {
  throw new Error(`not implemented: ${values.length}`);
}

/** 0에서 시작하는 막대의 왼쪽 끝과 길이. 눈금 전체가 1이다 */
export function barOf(value: number, scale: BarScale): { start: number; length: number } {
  throw new Error(`not implemented: ${value}, ${scale.low}`);
}
