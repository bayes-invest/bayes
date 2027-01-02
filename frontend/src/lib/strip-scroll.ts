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

/**
 * 가로로 넘기는 줄을 duration(ms) 동안 민다. 돌려주는 함수를 부르면 멈춘다.
 * 동작 줄이기를 켠 기기에서는 브라우저가 scroll-behavior를 무시하므로 직접 옮긴다.
 */
export function slideStrip(
  strip: { scrollLeft: number },
  distance: number,
  duration: number,
): () => void {
  const from = strip.scrollLeft;
  if (distance === 0 || !(duration > 0)) {
    strip.scrollLeft = from + distance;
    return () => {};
  }
  const began = performance.now();
  const step = () => {
    const progress = Math.min(1, (performance.now() - began) / duration);
    strip.scrollLeft = from + distance * easeInOut(progress);
    if (progress < 1) frame = requestAnimationFrame(step);
  };
  let frame = requestAnimationFrame(step);
  return () => cancelAnimationFrame(frame);
}

const easeInOut = (progress: number) =>
  progress < 0.5 ? 4 * progress ** 3 : 1 - (2 - 2 * progress) ** 3 / 2;
