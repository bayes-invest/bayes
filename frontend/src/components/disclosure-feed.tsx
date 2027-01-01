'use client';

import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import type { Closures } from '@/lib/closures';
import { type DisclosureListView, fetchImportantDisclosures } from '@/lib/disclosures';
import { catchUp, openFeed, receive, selectType } from '@/lib/feed-state';
import { firstReadableRow } from '@/lib/reading-row';
import { useRefresh } from '@/lib/use-refresh';
import { DayGraph } from './day-graph';
import { DisclosureTimeline } from './disclosure-timeline';
import { ListLayout } from './list-layout';
import { NoDisclosureDay } from './no-disclosure-day';
import { TypeTabs } from './type-tabs';

const TIMEOUT_MS = 10_000;

type Props = { initial: DisclosureListView; initialClosures?: Closures | null };

export function DisclosureFeed({ initial, initialClosures = null }: Props) {
  const [feed, setFeed] = useState(() => openFeed(initial));
  const [picks, setPicks] = useState(0);
  const listRef = useRef<HTMLDivElement>(null);
  const readingRef = useRef<{ row: Element; top: number } | null>(null);
  const caughtUpRef = useRef(false);
  const dateRef = useRef(initial.date);

  const refresh = useCallback(async () => {
    try {
      const { data } = await fetchImportantDisclosures(
        {},
        { cache: 'no-store', signal: AbortSignal.timeout(TIMEOUT_MS) },
      );
      const reading = findReadingRow(listRef.current);
      readingRef.current = reading;
      const caughtUp = caughtUpRef.current;
      caughtUpRef.current = true;
      setFeed((current) =>
        caughtUp ? receive(current, data, reading === null) : catchUp(current, data),
      );
    } catch {
      // 보이던 목록을 두고 다음 차례에 다시 부른다
    }
  }, []);
  useRefresh(refresh);

  // 아래를 읽는 중에 위로 공시가 들어오면 읽던 줄을 제자리에 둔다. 날짜가 바뀌면 처음부터 보인다
  useLayoutEffect(() => {
    const reading = readingRef.current;
    readingRef.current = null;
    if (dateRef.current !== feed.list.date) {
      dateRef.current = feed.list.date;
      if (window.scrollY > 0) window.scrollTo(0, 0);
      return;
    }
    if (!reading?.row.isConnected) return;
    const moved = reading.row.getBoundingClientRect().top - reading.top;
    if (moved !== 0) window.scrollBy(0, moved);
  }, [feed]);

  const select = (type: string | null) => {
    if (type === feed.selectedType) return;
    readingRef.current = null;
    // 목록 중간에서 유형을 바꾸면 고른 유형의 첫 공시부터 보인다
    if (listRef.current) {
      const hidden = listRef.current.getBoundingClientRect().top - coveredHeight(listRef.current);
      if (hidden < 0) window.scrollBy(0, hidden);
    }
    setPicks((count) => count + 1);
    setFeed((current) => selectType(current, type));
  };

  const { list, typeOrder, selectedType, freshRceptNos } = feed;
  if (list.items.length === 0) {
    return (
      <NoDisclosureDay
        date={list.date}
        dateText={list.dateText}
        initialClosures={initialClosures}
      />
    );
  }
  return (
    <ListLayout
      dateText={list.dateText}
      visual={<DayGraph items={list.items} selectedType={selectedType} />}
      controls={
        <TypeTabs
          items={list.items}
          order={typeOrder}
          selectedType={selectedType}
          onSelect={select}
        />
      }
    >
      <div
        ref={listRef}
        className="flex-1 scroll-mt-[calc(3.25rem+1px)] pt-3 pr-[calc(var(--spacing-gutter)-12px)] pb-8 pl-gutter pc:scroll-mt-0 pc:pt-4.5 pc:pr-15 pc:pb-16 pinned:scroll-mt-19"
      >
        {/* 유형을 고를 때만 새로 그려 나타나게 한다. 새 공시가 들어올 때는 그대로 둔다 */}
        <div key={picks} className={picks > 0 ? 'motion-safe:animate-appear' : ''}>
          <DisclosureTimeline
            items={
              selectedType
                ? list.items.filter(({ typeLabel }) => typeLabel === selectedType)
                : list.items
            }
            latestSeenAtText={list.items[0].seenAtText}
            freshRceptNos={freshRceptNos}
          />
        </div>
      </div>
    </ListLayout>
  );
}

/** 고정된 로고 줄(PC)이나 유형 탭(휴대폰)이 가리는 높이. 목록의 scroll-margin에 적어 둔 값이다 */
function coveredHeight(list: HTMLElement): number {
  return parseFloat(getComputedStyle(list).scrollMarginTop) || 0;
}

/** 목록 위쪽을 지나 읽는 중이면 지금 보이는 첫 줄, 아니면 null */
function findReadingRow(list: HTMLElement | null) {
  if (!list) return null;
  const rows = [...list.querySelectorAll('a')];
  const tops = rows.map((row) => row.getBoundingClientRect().top);
  const index = firstReadableRow(tops, coveredHeight(list));
  return index === null ? null : { row: rows[index], top: tops[index] };
}
