import { useSearchParams } from 'next/navigation';
import { useState } from 'react';
import { choiceOf, type StatChoice } from './stat-list';

/** 고른 시장과 기간. 주소에도 적어 다른 유형을 보고 돌아와도 이어진다 */
export function useStatChoice(hrefOf: (choice: StatChoice) => string) {
  const params = useSearchParams();
  const query = params?.toString() ?? '';
  const [seen, setSeen] = useState(query);
  const [choice, setChoice] = useState(() => choiceOf(params));
  // 메뉴나 뒤로 가기로 주소만 바뀌면 화면은 그대로 남아 있어 여기서 맞춘다
  if (query !== seen) {
    setSeen(query);
    setChoice(choiceOf(params));
  }

  const choose = (change: Partial<StatChoice>) => {
    const next = { ...choice, ...change };
    setChoice(next);
    window.history.replaceState(null, '', hrefOf(next));
  };
  return [choice, choose] as const;
}
