import { connection } from 'next/server';
import { DisclosureTimeline } from '@/components/disclosure-timeline';
import { DisclosureUnavailable, Way, WaySheet } from '@/components/disclosure-unavailable';
import { loadTodayDisclosures } from '@/lib/today-disclosures';

const NO_FRESH: ReadonlySet<string> = new Set();

/** 없는 공시. 오늘의 공시를 바로 이어 보이고, 보일 공시가 없으면 목록으로 가는 줄만 둔다 */
export default async function DisclosureNotFound() {
  await connection();
  const response = await loadTodayDisclosures(new Date());
  const items = response?.data.items ?? [];

  return (
    <DisclosureUnavailable title="찾을 수 없는 공시예요" disclaimer={response?.meta.disclaimer}>
      {response && items.length > 0 ? (
        <section className="flex-1 rounded-t-lg bg-page pt-7 pr-[calc(var(--spacing-gutter)-12px)] pb-8 pl-gutter pc:mx-gutter pc:mb-10 pc:rounded-b-lg pc:pt-9 pc:pr-5 pc:pb-14 pc:pl-8">
          <div className="mb-1 flex flex-wrap items-baseline gap-x-2">
            <h2 className="text-lead leading-[1.35] font-heavy">주요 공시</h2>
            <p className="text-label text-ink-secondary tabular-nums">{response.data.dateText}</p>
          </div>
          <DisclosureTimeline
            items={items}
            latestSeenAtText={items[0].seenAtText}
            freshRceptNos={NO_FRESH}
          />
        </section>
      ) : (
        <WaySheet>
          <Way href="/">주요 공시 보기</Way>
        </WaySheet>
      )}
    </DisclosureUnavailable>
  );
}
