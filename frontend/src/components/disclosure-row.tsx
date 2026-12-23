import { dartUrl } from '@/lib/dart-url';
import type { DisclosureItem } from '@/lib/disclosures';

export function DisclosureRow({ item }: { item: DisclosureItem }) {
  return (
    <a
      href={dartUrl(item.rceptNo)}
      target="_blank"
      rel="noopener noreferrer"
      className="flex items-center gap-2 rounded-lg border border-line bg-card p-4"
    >
      <span className="min-w-0 flex-1">
        <span className="block text-lg leading-normal font-bold">{item.corpName}</span>
        <span className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-ink-secondary">
          {item.typeLabel && <span className="font-medium text-brand">{item.typeLabel}</span>}
          {item.marketText && <span>{item.marketText}</span>}
          {item.correction && (
            <span className="rounded-sm bg-brand-subtle px-2 font-medium text-brand">정정</span>
          )}
        </span>
      </span>
      {item.seenAtText && (
        <span className="text-sm text-ink-secondary tabular-nums">{item.seenAtText}</span>
      )}
      <Chevron />
    </a>
  );
}

function Chevron() {
  return (
    <svg
      viewBox="0 0 20 20"
      aria-hidden="true"
      className="size-5 shrink-0 text-ink-muted"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.75"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d="M7.5 4.5 13 10l-5.5 5.5" />
    </svg>
  );
}
