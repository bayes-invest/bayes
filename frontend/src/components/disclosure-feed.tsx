'use client';

import { useCallback, useState } from 'react';
import { type DisclosureListView, fetchImportantDisclosures } from '@/lib/disclosures';
import { mergeDisclosures } from '@/lib/merge-disclosures';
import { useRefresh } from '@/lib/use-refresh';
import { DisclosureRow } from './disclosure-row';

const TIMEOUT_MS = 10_000;

export function DisclosureFeed({ initial }: { initial: DisclosureListView }) {
  const [list, setList] = useState(initial);

  const refresh = useCallback(async () => {
    try {
      const { data } = await fetchImportantDisclosures(
        {},
        { cache: 'no-store', signal: AbortSignal.timeout(TIMEOUT_MS) },
      );
      setList((current) => mergeDisclosures(current, data));
    } catch {
      // 보이던 목록을 두고 다음 차례에 다시 부른다
    }
  }, []);
  useRefresh(refresh);

  return (
    <>
      <p className="mt-1 mb-4 text-sm text-ink-secondary tabular-nums">{list.dateText}</p>
      {list.items.length === 0 ? (
        <p>오늘 올라온 중요 공시가 아직 없습니다</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {list.items.map((item) => (
            <li key={item.rceptNo}>
              <DisclosureRow item={item} />
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
