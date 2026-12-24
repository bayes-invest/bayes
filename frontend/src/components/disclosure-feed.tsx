'use client';

import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import type { Closures } from '@/lib/closures';
import { type DisclosureListView, fetchImportantDisclosures } from '@/lib/disclosures';
import { catchUp, openFeed, receive, selectType } from '@/lib/feed-state';
import { useRefresh } from '@/lib/use-refresh';
import { DayGraph } from './day-graph';
import { DisclosureTimeline } from './disclosure-timeline';
import { ListHead } from './list-head';
import { NoDisclosureDay } from './no-disclosure-day';
import { TypeTabs } from './type-tabs';

const TIMEOUT_MS = 10_000;

type Props = { initial: DisclosureListView; initialClosures?: Closures | null };

export function DisclosureFeed({ initial, initialClosures = null }: Props) {
  const [feed, setFeed] = useState(() => openFeed(initial));
  const sheetRef = useRef<HTMLDivElement>(null);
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
    readingRef.current = null;
    // 목록 중간에서 유형을 바꾸면 고른 유형의 첫 공시부터 보인다
    const sheetTop = sheetRef.current?.getBoundingClientRect().top ?? 0;
    if (sheetTop < 0) window.scrollBy(0, sheetTop);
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
    <>
      <ListHead dateText={list.dateText}>
        <DayGraph items={list.items} selectedType={selectedType} />
      </ListHead>
      <div ref={sheetRef} className="flex flex-1 flex-col [overflow-anchor:none]">
        <TypeTabs
          items={list.items}
          order={typeOrder}
          selectedType={selectedType}
          onSelect={select}
        />
        <div
          ref={listRef}
          className="flex-1 bg-page pt-3 pr-[calc(var(--spacing-gutter)-12px)] pb-8 pl-gutter pc:mx-gutter pc:mb-10 pc:rounded-b-lg pc:pt-4 pc:pr-5 pc:pb-14 pc:pl-8"
        >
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
    </>
  );
}

/** 목록 위쪽이 화면 밖이면 지금 보이는 첫 줄, 아니면 null */
function findReadingRow(list: HTMLElement | null) {
  if (!list || list.getBoundingClientRect().top >= 0) return null;
  for (const row of list.querySelectorAll('a')) {
    const { top } = row.getBoundingClientRect();
    if (top >= 0) return { row, top };
  }
  return null;
}
