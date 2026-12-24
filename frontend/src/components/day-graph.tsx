import { type CSSProperties, type PointerEvent, useEffect, useRef, useState } from 'react';
import { type DayColumn, dayColumns } from '@/lib/day-columns';
import type { DisclosureItem } from '@/lib/disclosures';
import styles from './day-graph.module.css';

type Props = { items: DisclosureItem[]; selectedType: string | null };

/** 점 하나가 공시 1건. 같은 내용을 목록이 글자로 주므로 낭독기에는 설명만 읽힌다 (REQ-WEB-16) */
export function DayGraph({ items, selectedType }: Props) {
  const plotRef = useRef<HTMLDivElement>(null);
  const [active, setActive] = useState<number | null>(null);
  const columns = dayColumns(items);
  const most = Math.max(1, ...columns.map((column) => column.items.length));
  const shown = (item: DisclosureItem) => !selectedType || item.typeLabel === selectedType;

  useEffect(() => {
    if (active === null) return;
    const closeOutside = ({ target }: Event) => {
      if (!plotRef.current?.contains(target as Node)) setActive(null);
    };
    document.addEventListener('pointerdown', closeOutside);
    return () => document.removeEventListener('pointerdown', closeOutside);
  }, [active]);

  const point = ({ clientX, currentTarget }: PointerEvent) => {
    const { left, width } = currentTarget.getBoundingClientRect();
    const index = Math.floor(((clientX - left) / width) * columns.length);
    setActive(Math.min(columns.length - 1, Math.max(0, index)));
  };

  const activeColumn = active === null ? undefined : columns[active];
  return (
    <figure
      className="relative mt-7 pc:mt-0"
      style={{ '--columns': columns.length, '--most': most } as CSSProperties}
    >
      <div
        ref={plotRef}
        aria-hidden="true"
        data-testid="day-graph"
        className={`${styles.plot} border-b border-ink-secondary`}
        onPointerMove={point}
        onPointerDown={point}
        onPointerLeave={({ pointerType }) => pointerType === 'mouse' && setActive(null)}
      >
        {columns.map((column, index) => (
          <div
            key={column.startText}
            className={[
              styles.column,
              isTick(column, columns.length) && styles.tick,
              index === active && styles.active,
            ]
              .filter(Boolean)
              .join(' ')}
          >
            {column.items.toReversed().map((item) => (
              <i
                key={item.rceptNo}
                data-shown={shown(item)}
                className={`${styles.dot} transition-colors duration-200 ${shown(item) ? 'bg-brand' : 'bg-dot-muted'}`}
              />
            ))}
          </div>
        ))}
      </div>
      <div
        aria-hidden="true"
        className={`${styles.axisFrame} mt-1.5 text-note text-ink-secondary tabular-nums`}
      >
        <div className={styles.axis}>
          {columns.map(
            (column, index) =>
              isTick(column, columns.length) && (
                <span
                  key={column.startText}
                  style={{ gridColumnStart: index + 1 }}
                  className={`row-start-1 flex w-0 justify-center whitespace-nowrap ${isMinorTick(column, columns.length) ? styles.minor : ''}`}
                >
                  {column.startText}
                </span>
              ),
          )}
        </div>
      </div>
      <figcaption className="mt-2 text-note text-ink-secondary">
        점 하나가 공시 1건이에요
      </figcaption>
      {active !== null && activeColumn && (
        <p
          aria-hidden="true"
          style={{ '--at': (active + 0.5) / columns.length } as CSSProperties}
          className="pointer-events-none absolute -top-3.5 left-[clamp(min(4.75rem,50%),calc(var(--at)*100%),calc(100%-min(4.75rem,50%)))] z-10 w-38 max-w-full -translate-x-1/2 rounded-sm bg-ink py-1 text-center text-note text-page tabular-nums"
        >
          {activeColumn.startText} - {activeColumn.endText}{' '}
          <b className="ml-0.5 font-heavy">{activeColumn.items.filter(shown).length}건</b>
        </p>
      )}
    </figure>
  );
}

/** 3시간마다. 축이 길어진 날은 글자가 겹치지 않게 6시간마다 */
function tickHours(columnCount: number): number {
  return columnCount > 32 ? 6 : 3;
}

function isTick({ startText }: DayColumn, columnCount: number): boolean {
  const [hour, minute] = startText.split(':').map(Number);
  return minute === 0 && hour % tickHours(columnCount) === 0;
}

function isMinorTick({ startText }: DayColumn, columnCount: number): boolean {
  return (Number(startText.slice(0, 2)) / tickHours(columnCount)) % 2 === 1;
}
