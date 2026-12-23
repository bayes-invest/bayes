import { dartUrl } from '@/lib/dart-url';
import type { DisclosureItem } from '@/lib/disclosures';

export function DisclosureRow({ item }: { item: DisclosureItem }) {
  return (
    <a
      href={dartUrl(item.rceptNo)}
      target="_blank"
      rel="noopener noreferrer"
      className="grid grid-cols-[max-content_minmax(0,1fr)] items-baseline gap-x-4 py-3 text-sm hover:bg-page active:bg-page sm:grid-cols-[max-content_minmax(0,15rem)_minmax(0,1fr)_max-content]"
    >
      <span className="col-start-2 row-start-1 truncate text-base font-bold">{item.corpName}</span>
      <span className="col-start-2 flex flex-wrap gap-x-2 sm:contents">
        <span className="font-medium sm:col-start-3 sm:row-start-1">
          {item.correction && '[정정] '}
          {item.typeLabel}
        </span>
        {item.marketText && (
          <span className="text-ink-secondary sm:col-start-4 sm:row-start-1">
            {item.marketText}
          </span>
        )}
      </span>
      <span className="col-start-1 row-start-1 min-w-10 text-ink-secondary tabular-nums">
        {item.seenAtText}
      </span>
    </a>
  );
}
