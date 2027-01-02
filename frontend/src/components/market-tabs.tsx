import { useId } from 'react';
import { MARKET_NAMES, MARKETS, type StatMarket } from '@/lib/stat-list';
import styles from './market-tabs.module.css';

type Props = { selected: StatMarket; onSelect: (market: StatMarket) => void };

export function MarketTabs({ selected, onSelect }: Props) {
  const name = useId();
  return (
    <fieldset className={`relative mt-4 -ml-2 min-w-0 ${styles.market}`}>
      <legend className="sr-only">시장</legend>
      <div className="flex flex-wrap gap-2">
        {MARKETS.map((market) => (
          <div key={market} className="contents">
            <input
              type="radio"
              name={name}
              id={`${name}-${market}`}
              checked={market === selected}
              onChange={() => onSelect(market)}
            />
            <label
              htmlFor={`${name}-${market}`}
              className="flex min-h-11 min-w-11 cursor-pointer items-center justify-center rounded-sm px-2 text-label font-medium text-ink-secondary transition-colors duration-150 hover:text-brand active:bg-panel-strong active:text-ink active:duration-0"
            >
              {MARKET_NAMES[market]}
            </label>
          </div>
        ))}
      </div>
    </fieldset>
  );
}
