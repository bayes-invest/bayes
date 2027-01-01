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
    <div className="sticky top-0 z-10 bg-page pc:static pc:mt-8 pc:bg-transparent">
      <div
        role="group"
        aria-label="공시 유형"
        className="flex gap-2 overflow-x-auto border-b border-line px-[calc(var(--spacing-gutter)-6px)] [scrollbar-width:none] pc:-mx-3 pc:flex-col pc:gap-0 pc:overflow-visible pc:border-b-0 pc:px-0"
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
      className="relative flex min-h-13 flex-none cursor-pointer items-center gap-1.5 px-1.5 text-body font-medium text-ink-secondary hover:text-ink focus-visible:-outline-offset-2 aria-pressed:font-heavy aria-pressed:text-ink aria-pressed:after:absolute aria-pressed:after:inset-x-1.5 aria-pressed:after:bottom-0 aria-pressed:after:h-0.75 aria-pressed:after:bg-brand narrow:text-label pc:min-h-12 pc:justify-between pc:rounded-sm pc:px-3 pc:transition-colors pc:duration-150 pc:not-first:before:absolute pc:not-first:before:inset-x-3 pc:not-first:before:top-0 pc:not-first:before:h-px pc:not-first:before:bg-line pc:hover:bg-panel-pressed pc:aria-pressed:text-brand pc:aria-pressed:after:hidden"
    >
      {label} <span className="tabular-nums">{count}</span>
    </button>
  );
}
