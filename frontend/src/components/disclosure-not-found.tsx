'use client';

import { useEffect, useState } from 'react';
import {
  type ApiResponse,
  type DisclosureListView,
  fetchImportantDisclosures,
} from '@/lib/disclosures';
import { DisclosureTimeline } from './disclosure-timeline';
import { DisclosureUnavailable, Way, Ways } from './disclosure-unavailable';

const TIMEOUT_MS = 10_000;
const NO_FRESH: ReadonlySet<string> = new Set();

/** 없는 공시. 오늘의 공시를 이어 보이고, 부르는 중이거나 보일 공시가 없으면 목록으로 가는 줄만 둔다 */
export function DisclosureNotFound() {
  const [today, setToday] = useState<ApiResponse<DisclosureListView> | null>(null);

  useEffect(() => {
    let left = false;
    fetchImportantDisclosures({}, { cache: 'no-store', signal: AbortSignal.timeout(TIMEOUT_MS) })
      .then((response) => {
        if (!left) setToday(response);
      })
      .catch(() => {
        // 목록으로 가는 줄을 그대로 둔다
      });
    return () => {
      left = true;
    };
  }, []);

  return (
    <DisclosureUnavailable title="찾을 수 없는 공시예요" disclaimer={today?.meta.disclaimer}>
      {today && today.data.items.length > 0 ? (
        <TodayList list={today.data} />
      ) : (
        <Ways>
          <Way href="/">주요 공시 보기</Way>
        </Ways>
      )}
    </DisclosureUnavailable>
  );
}

function TodayList({ list }: { list: DisclosureListView }) {
  return (
    <section className="flex-1 pt-7 pr-[calc(var(--spacing-gutter)-12px)] pb-8 pl-gutter pc:grid pc:grid-cols-2 pc:gap-18 pc:pt-14 pc:pr-gutter pc:pb-16">
      <div className="mb-1 flex flex-wrap items-baseline gap-x-2 pc:block pc:pt-3">
        <h2 className="text-lead leading-[1.35] font-heavy pc:text-title">주요 공시</h2>
        <p className="text-label font-medium text-ink-secondary tabular-nums pc:mt-2">
          {list.dateText}
        </p>
      </div>
      <DisclosureTimeline
        items={list.items}
        latestSeenAtText={list.items[0].seenAtText}
        freshRceptNos={NO_FRESH}
      />
    </section>
  );
}
