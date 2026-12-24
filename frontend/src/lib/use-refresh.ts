import { useEffect } from 'react';

const INTERVAL_MS = 30_000;

/** 처음 한 번과 30초마다 부른다. 탭이 가려진 동안은 쉬고 다시 보이면 바로 부른다. refresh는 고정된 함수여야 한다. */
export function useRefresh(refresh: () => void) {
  useEffect(() => {
    const refreshIfVisible = () => {
      if (document.visibilityState === 'visible') refresh();
    };
    refreshIfVisible();
    const timer = setInterval(refreshIfVisible, INTERVAL_MS);
    document.addEventListener('visibilitychange', refreshIfVisible);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', refreshIfVisible);
    };
  }, [refresh]);
}
