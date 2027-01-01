type Span = { left: number; right: number };

/**
 * 가로로 넘기는 줄에서 고른 칸이 다 보이게 하려면 얼마나 넘겨야 하는지.
 * 이미 다 보이면 0이다. 칸이 줄보다 넓으면 앞부분을 보인다.
 */
export function distanceToReveal(tab: Span, strip: Span, inset: number): number {
  const before = tab.left - (strip.left + inset);
  const after = tab.right - (strip.right - inset);
  if (before < 0) return before;
  return after > 0 ? Math.min(after, before) : 0;
}
