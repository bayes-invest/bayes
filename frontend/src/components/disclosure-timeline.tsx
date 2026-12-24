import type { DisclosureItem } from '@/lib/disclosures';
import { groupBySeenAt } from '@/lib/group-by-seen-at';
import { DisclosureRow } from './disclosure-row';

type Props = {
  items: DisclosureItem[];
  latestSeenAtText: string | null;
  freshRceptNos: ReadonlySet<string>;
};

export function DisclosureTimeline({ items, latestSeenAtText, freshRceptNos }: Props) {
  return (
    <ol
      role="list"
      className="[--rail:20px] [--time:3.25rem] narrow:[--rail:18px] narrow:[--time:3.125rem] pc:[--rail:24px] pc:[--time:6rem]"
    >
      {groupBySeenAt(items).map(({ seenAtText, items: group }) => {
        const latest = seenAtText !== null && seenAtText === latestSeenAtText;
        const freshGroup = group.every(({ rceptNo }) => freshRceptNos.has(rceptNo));
        return (
          // 새 공시는 묶음 앞에 붙으므로 맨 끝 공시가 묶음의 변하지 않는 이름이다
          <li
            key={group[group.length - 1].rceptNo}
            className={`group/slot grid ${freshGroup ? 'motion-safe:animate-open' : ''}`}
          >
            <div className="relative grid min-h-0 grid-cols-[var(--time)_minmax(0,1fr)] overflow-clip [overflow-clip-margin:16px]">
              <Rail latest={latest} />
              <p
                className={`pt-4.5 text-label tabular-nums narrow:text-note pc:pt-5.5 ${latest ? 'font-heavy text-brand' : 'font-bold text-ink-secondary'}`}
              >
                {seenAtText}
              </p>
              <ul role="list" className="ml-(--rail) py-1.5">
                {group.map((item) => {
                  const fresh = freshRceptNos.has(item.rceptNo);
                  return (
                    <li
                      key={item.rceptNo}
                      className={`grid ${fresh && !freshGroup ? 'motion-safe:animate-open' : ''}`}
                    >
                      <div className="min-h-0 overflow-clip [overflow-clip-margin:4px]">
                        <DisclosureRow item={item} fresh={fresh} />
                      </div>
                    </li>
                  );
                })}
              </ul>
            </div>
          </li>
        );
      })}
    </ol>
  );
}

/** 묶음 사이의 구분선, 세로선, 점 */
function Rail({ latest }: { latest: boolean }) {
  return (
    <span aria-hidden="true" className="contents">
      <span className="absolute top-0 right-3 left-[calc(var(--time)+var(--rail)+12px)] h-px bg-line group-first/slot:hidden narrow:left-[calc(var(--time)+var(--rail)+8px)] pc:left-[calc(var(--time)+var(--rail)+16px)]" />
      <span className="absolute inset-y-0 left-[calc(var(--time)+var(--rail)/2-1px)] w-0.5 bg-panel-pressed group-first/slot:top-7 group-last/slot:bottom-auto group-last/slot:h-7 group-only/slot:hidden pc:group-first/slot:top-8.5 pc:group-last/slot:h-8.5" />
      <span
        className={`absolute top-5.75 left-[calc(var(--time)+var(--rail)/2-6px)] size-3 rounded-full border-3 ring-3 ring-page pc:top-6.75 pc:left-[calc(var(--time)+var(--rail)/2-7px)] pc:size-3.5 ${latest ? 'border-brand bg-brand' : 'border-line bg-page'}`}
      />
    </span>
  );
}
