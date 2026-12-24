import { useEffect, useState } from 'react';
import { type Closures, fetchClosures, type UpcomingClosure } from '@/lib/closures';
import { ListHead } from './list-head';
import { MonthCalendar } from './month-calendar';
import { NoticeSheet } from './notice-sheet';

const TIMEOUT_MS = 10_000;
const RETRY_MS = 30_000;
const NO_DISCLOSURE_YET = '오늘 올라온 주요 공시가 아직 없어요';

type Props = { date: string; dateText: string; initialClosures: Closures | null };

/** 휴일 자료를 모르면 이유와 다음 접수일을 말하지 않고 안내 한 줄만 보인다 (REQ-WEB-38) */
export function NoDisclosureDay({ date, dateText, initialClosures }: Props) {
  const closures = useClosures(date, initialClosures);
  if (!closures) {
    return (
      <>
        <ListHead dateText={dateText} />
        <NoticeSheet>{NO_DISCLOSURE_YET}</NoticeSheet>
      </>
    );
  }

  const { reasonText, nextFilingDateText, upcoming, months } = closures;
  return (
    <>
      <ListHead dateText={dateText}>
        <MonthCalendar key={date} today={date} months={months} />
      </ListHead>
      <div className="flex-1 rounded-t-lg bg-page px-gutter pt-8 pb-10 narrow:pt-7 pc:mx-gutter pc:mb-10 pc:grid pc:flex-none pc:grid-cols-2 pc:items-start pc:gap-18 pc:rounded-b-lg pc:px-10 pc:py-12">
        <section>
          {reasonText && <p className="text-label font-bold text-brand">{reasonText}</p>}
          <h2 className="mt-1 text-title font-heavy text-balance">
            {reasonText ? '오늘은 공시가 올라오지 않는 날이에요' : NO_DISCLOSURE_YET}
          </h2>
          {nextFilingDateText && (
            <dl className="mt-4 flex flex-wrap items-baseline gap-x-4 pc:mt-6">
              <dt className="text-label text-ink-secondary">다음 접수일</dt>
              <dd className="text-body font-bold tabular-nums">{nextFilingDateText}</dd>
            </dl>
          )}
        </section>
        {upcoming.length > 0 && (
          <section className="mt-8 border-t border-line pt-6 pc:mt-0 pc:border-t-0 pc:pt-0">
            <h3 className="text-lead leading-normal font-heavy">다가오는 휴장일</h3>
            <ul
              role="list"
              className="@container mt-2 [--day:7.25rem] [--rail:1.75rem] narrow:[--day:6.5rem] narrow:[--rail:1.625rem]"
            >
              {upcoming.map((closure) => (
                <UpcomingRow key={closure.date} {...closure} />
              ))}
            </ul>
          </section>
        )}
      </div>
    </>
  );
}

function UpcomingRow({ date, dateText, yearText, name, marketOnly }: UpcomingClosure) {
  return (
    <li className="group/day relative grid grid-cols-[var(--day)_minmax(0,1fr)] items-baseline gap-x-(--rail) py-3 @max-[14rem]:grid-cols-1">
      <span
        aria-hidden="true"
        className="absolute inset-y-0 left-[calc(var(--day)+var(--rail)/2-0.3125rem)] w-0.5 bg-panel-pressed group-first/day:top-6 group-last/day:bottom-auto group-last/day:h-6 group-only/day:hidden @max-[14rem]:hidden"
      />
      <span
        aria-hidden="true"
        className="absolute top-4.5 left-[calc(var(--day)+var(--rail)/2-0.625rem)] size-3 rounded-full border-3 border-line bg-page ring-3 ring-page @max-[14rem]:hidden"
      />
      <time dateTime={date} className="text-label font-bold text-ink-secondary tabular-nums">
        {dateText}
        {yearText && <span className="block text-note leading-normal font-normal">{yearText}</span>}
      </time>
      <span className="text-body leading-normal font-bold">
        {name}
        {marketOnly && (
          <span className="block text-note leading-normal font-normal text-ink-secondary">
            주식시장만 쉬고 공시는 올라와요
          </span>
        )}
      </span>
    </li>
  );
}

/**
 * 서버가 받아 온 것이 그날 것이 아니면(자정이 지났거나 받지 못함) 다시 부른다.
 * 실패하면 30초 뒤 다시 부르고, 휴일 자료가 없다는 답이면 다시 부르지 않는다.
 */
function useClosures(date: string, initial: Closures | null) {
  const [closures, setClosures] = useState(initial);
  const loaded = closures?.date === date;

  useEffect(() => {
    if (loaded) return;
    let left = false;
    let retry: ReturnType<typeof setTimeout> | undefined;
    const load = async () => {
      try {
        const next = await fetchClosures({ date }, { signal: AbortSignal.timeout(TIMEOUT_MS) });
        if (!left) setClosures(next);
      } catch {
        if (!left) retry = setTimeout(load, RETRY_MS);
      }
    };
    load();
    return () => {
      left = true;
      clearTimeout(retry);
    };
  }, [date, loaded]);

  return loaded ? closures : null;
}
