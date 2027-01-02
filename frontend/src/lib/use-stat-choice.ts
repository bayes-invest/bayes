import { useSearchParams } from 'next/navigation';
import { useState } from 'react';
import { choiceOf, type StatChoice } from './stat-list';

/** 고른 시장과 기간. 주소에도 적어 다른 유형을 보고 돌아와도 이어진다 */
export function useStatChoice(hrefOf: (choice: StatChoice) => string) {
  const params = useSearchParams();
  const [choice, setChoice] = useState(() => choiceOf(params));

  const choose = (change: Partial<StatChoice>) => {
    const next = { ...choice, ...change };
    setChoice(next);
    window.history.replaceState(null, '', hrefOf(next));
  };
  return [choice, choose] as const;
}
