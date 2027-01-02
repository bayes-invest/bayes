import { useSyncExternalStore } from 'react';

/** globals.css의 pc 분기점과 같다 */
const PC = '(min-width: 60rem)';

function watch(onChange: () => void) {
  const query = window.matchMedia(PC);
  query.addEventListener('change', onChange);
  return () => query.removeEventListener('change', onChange);
}

/** 서버에서는 false다. 배치는 CSS로 나누고, 누를 때의 동작에만 쓴다 */
export function usePc() {
  return useSyncExternalStore(
    watch,
    () => window.matchMedia(PC).matches,
    () => false,
  );
}
