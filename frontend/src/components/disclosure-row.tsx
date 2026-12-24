import { dartUrl } from '@/lib/dart-url';
import type { DisclosureItem } from '@/lib/disclosures';

export function DisclosureRow({ item, fresh }: { item: DisclosureItem; fresh: boolean }) {
  return (
    <a
      href={dartUrl(item.rceptNo)}
      target="_blank"
      rel="noopener noreferrer"
      className={`group/row grid scroll-mt-16 grid-cols-[minmax(0,1fr)_20px] items-center rounded-sm px-3 py-2.5 transition-colors duration-150 hover:bg-panel active:bg-panel-pressed narrow:grid-cols-[minmax(0,1fr)] narrow:pr-1 narrow:pl-2 pc:grid-cols-[20rem_minmax(0,1fr)_5rem_20px] pc:items-baseline pc:gap-x-6 pc:px-4 pc:py-3.5 ${fresh ? 'animate-tint' : ''}`}
    >
      <span className="truncate text-lead leading-[1.4] font-heavy tracking-[-0.02em]">
        {item.corpName}
      </span>{' '}
      <span className="col-start-1 row-start-2 flex min-w-0 flex-wrap items-baseline gap-x-2 narrow:gap-x-1 pc:contents">
        <span className="text-body leading-normal font-bold text-brand narrow:text-label pc:col-start-2 pc:row-start-1">
          {item.correction && <span className="font-normal text-ink-secondary">{'[정정] '}</span>}
          {item.typeLabel}
        </span>{' '}
        {item.marketText && (
          <span className="text-note text-ink-secondary pc:col-start-3 pc:row-start-1 pc:text-label">
            {item.marketText}
          </span>
        )}
      </span>
      <svg
        viewBox="0 0 24 24"
        aria-hidden="true"
        className="col-start-2 row-span-2 row-start-1 size-5 fill-none stroke-current stroke-[1.75] text-ink-secondary [stroke-linecap:round] [stroke-linejoin:round] group-hover/row:text-brand narrow:hidden pc:col-start-4 pc:row-span-1 pc:self-center"
      >
        <path d="m9.5 6 6 6-6 6" />
      </svg>
    </a>
  );
}
