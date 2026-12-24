import { countByType } from '@/lib/count-by-type';
import type { DisclosureItem } from '@/lib/disclosures';

type Props = {
  items: DisclosureItem[];
  order: string[];
  selectedType: string | null;
  onSelect: (type: string | null) => void;
};

export function TypeTabs({ items, order, selectedType, onSelect }: Props) {
  const counts = new Map(countByType(items).map(({ typeLabel, count }) => [typeLabel, count]));

  return (
    <div className="sticky top-0 z-10 bg-panel-strong">
      <div
        role="group"
        aria-label="공시 유형"
        className="flex gap-2 overflow-x-auto rounded-t-lg border-b border-line bg-page px-[calc(var(--spacing-gutter)-6px)] pt-1 [scrollbar-width:none] pc:mx-gutter pc:gap-5 pc:px-6.5"
      >
        <Tab
          label="전체"
          count={items.length}
          selected={selectedType === null}
          onClick={() => onSelect(null)}
        />
        {order.map((label) => (
          <Tab
            key={label}
            label={label}
            count={counts.get(label) ?? 0}
            selected={selectedType === label}
            onClick={() => onSelect(label)}
          />
        ))}
      </div>
    </div>
  );
}

type TabProps = { label: string; count: number; selected: boolean; onClick: () => void };

function Tab({ label, count, selected, onClick }: TabProps) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      onClick={onClick}
      className="relative flex min-h-13 flex-none cursor-pointer items-center gap-1.5 px-1.5 text-body text-ink-secondary hover:text-ink focus-visible:-outline-offset-2 aria-pressed:font-heavy aria-pressed:text-ink aria-pressed:after:absolute aria-pressed:after:inset-x-1.5 aria-pressed:after:bottom-0 aria-pressed:after:h-0.75 aria-pressed:after:bg-brand narrow:text-label"
    >
      {label} <span className="tabular-nums">{count}</span>
    </button>
  );
}
