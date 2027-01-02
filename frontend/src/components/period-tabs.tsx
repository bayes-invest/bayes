import { useId } from 'react';
import { type StatWindow, WINDOW_NAMES } from '@/lib/disclosure-detail';
import styles from './period-tabs.module.css';

type PeriodTabsProps = {
  wins: StatWindow[];
  selected: StatWindow;
  onSelect: (win: StatWindow) => void;
};

export function PeriodTabs({ wins, selected, onSelect }: PeriodTabsProps) {
  const name = useId();
  return (
    <fieldset className={`relative mt-6 min-w-0 ${styles.period}`}>
      <legend className="sr-only">기간</legend>
      <div className="flex flex-wrap border-b border-line">
        {wins.map((win) => (
          <div key={win} className="contents">
            <input
              type="radio"
              name={name}
              id={`${name}-${win}`}
              checked={win === selected}
              onChange={() => onSelect(win)}
            />
            <label
              htmlFor={`${name}-${win}`}
              className="flex min-h-12 cursor-pointer items-center justify-center px-0.5 text-body font-medium whitespace-nowrap text-ink-secondary transition-colors duration-150 hover:text-brand active:rounded-t-sm active:bg-panel-strong active:text-ink active:duration-0"
            >
              {WINDOW_NAMES[win]}
            </label>
          </div>
        ))}
      </div>
    </fieldset>
  );
}
