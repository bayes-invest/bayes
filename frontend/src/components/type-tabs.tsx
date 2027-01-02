import { useCallback, useLayoutEffect, useRef } from 'react';
import { countByType } from '@/lib/count-by-type';
import type { DisclosureItem } from '@/lib/disclosures';
import { distanceToReveal, slideStrip } from '@/lib/strip-scroll';
import styles from './type-tabs.module.css';

type Props = {
  items: DisclosureItem[];
  order: string[];
  selectedType: string | null;
  onSelect: (type: string | null) => void;
};

export function TypeTabs({ items, order, selectedType, onSelect }: Props) {
  const counts = new Map(countByType(items).map(({ typeLabel, count }) => [typeLabel, count]));
  const stripRef = useRef<HTMLDivElement>(null);
  const stopSlideRef = useRef(() => {});

  // 휴대폰에서 끝에 걸친 유형을 고르면 이름과 건수가 다 보이게 탭 줄만 옮긴다.
  // scrollIntoView는 목록의 세로 위치까지 움직일 수 있어 쓰지 않는다
  const revealSelected = useCallback(() => {
    const strip = stripRef.current;
    const tab = strip?.querySelector('[aria-pressed="true"]');
    if (!strip || !tab) return;
    const inset = parseFloat(getComputedStyle(strip).paddingLeft) || 0;
    const distance = distanceToReveal(
      tab.getBoundingClientRect(),
      strip.getBoundingClientRect(),
      inset,
    );
    stopSlideRef.current();
    stopSlideRef.current = slideStrip(strip, distance, moveDuration());
  }, []);
  useLayoutEffect(revealSelected, [selectedType, revealSelected]);

  const select = (type: string | null) => {
    onSelect(type);
    if (type === selectedType) revealSelected();
  };

  return (
    <div className="sticky top-0 z-10 bg-page pc:static pc:mt-8 pc:bg-transparent">
      <div
        ref={stripRef}
        role="group"
        aria-label="공시 유형"
        className="flex gap-2 overflow-x-auto border-b border-line px-[calc(var(--spacing-gutter)-6px)] [scrollbar-width:none] pc:relative pc:isolate pc:-mx-3 pc:grid pc:auto-rows-fr pc:grid-cols-1 pc:gap-0 pc:overflow-visible pc:border-b-0 pc:px-0"
      >
        <Tab
          label="전체"
          count={items.length}
          selected={selectedType === null}
          onClick={() => select(null)}
        />
        {order.map((label) => (
          <Tab
            key={label}
            label={label}
            count={counts.get(label) ?? 0}
            selected={selectedType === label}
            onClick={() => select(label)}
          />
        ))}
        {/* 고른 유형의 흰 바탕(PC). 모든 줄의 높이가 같아 줄 수만큼만 옮긴다 */}
        <span
          aria-hidden="true"
          className={`absolute inset-x-0 top-0 -z-1 hidden rounded-sm bg-page pc:block ${styles.band}`}
          style={{
            height: `${100 / (order.length + 1)}%`,
            transform: `translateY(${(selectedType === null ? 0 : order.indexOf(selectedType) + 1) * 100}%)`,
          }}
        />
      </div>
    </div>
  );
}

/** 막대와 같은 길이(globals.css의 --move). 키보드로 고를 때는 0이다 */
function moveDuration(): number {
  return parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--move')) * 1000;
}

type TabProps = { label: string; count: number; selected: boolean; onClick: () => void };

function Tab({ label, count, selected, onClick }: TabProps) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      onClick={onClick}
      className="relative flex min-h-13 flex-none cursor-pointer items-center gap-1.5 px-1.5 text-body font-medium text-ink-secondary hover:text-ink active:text-ink focus-visible:-outline-offset-2 aria-pressed:font-heavy aria-pressed:text-ink aria-pressed:after:absolute aria-pressed:after:inset-x-1.5 aria-pressed:after:bottom-0 aria-pressed:after:h-0.75 aria-pressed:after:bg-brand narrow:text-label pc:min-h-12 pc:justify-between pc:rounded-sm pc:text-left pc:px-3 pc:not-aria-pressed:hover:text-brand pc:not-first:before:absolute pc:not-first:before:inset-x-3 pc:not-first:before:top-0 pc:not-first:before:h-px pc:not-first:before:bg-line pc:aria-pressed:after:hidden"
    >
      {label} <span className="shrink-0 tabular-nums">{count}</span>
    </button>
  );
}
