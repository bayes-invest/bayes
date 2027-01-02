'use client';

import { type ReactNode, useId, useState } from 'react';
import { scaleOf, statListHref, type TypeStats, windowsOf, WINDOWS } from '@/lib/stat-list';
import { usePc } from '@/lib/use-pc';
import { useStatChoice } from '@/lib/use-stat-choice';
import { MarketTabs } from './market-tabs';
import { PeriodBars } from './period-bars';
import { PeriodTabs } from './period-tabs';
import { PriceSource } from './price-source';
import { StatMethod } from './stat-method';
import { StatTable } from './stat-table';
import { TypeHelp } from './type-help';

export type StatBoardProps = {
  types: TypeStats[];
  /** API가 준 통계 고지 */
  notice?: string | null;
  /** 화면 제목과 기준 문장 */
  children?: ReactNode;
};

/** 면책이나 통계 고지를 받지 못하면 그리지 않는다 (REQ-DIS-15) */
export function StatBoard({ types, notice, children }: StatBoardProps): ReactNode {
  const [choice, choose] = useStatChoice(statListHref);
  // 통계를 다시 받으면 객체가 새로 생겨 이름으로 기억한다
  const [picked, setPicked] = useState<string>();
  const selected = types.find(({ name }) => name === picked) ?? types[0];
  const pc = usePc();
  const panelTitle = useId();
  if (!notice || !selected) return null;

  return (
    <main className="flex flex-1 flex-col tabular-nums pc:grid pc:grid-cols-2">
      <div className="px-gutter pt-6 pb-12 pc:pt-16 pc:pr-18 pc:pb-16">
        {children}
        <MarketTabs selected={choice.market} onSelect={(market) => choose({ market })} />
        <PeriodTabs wins={WINDOWS} selected={choice.win} onSelect={(win) => choose({ win })} />
        <StatTable
          types={types}
          choice={choice}
          selected={pc ? selected : null}
          onPick={pc ? ({ name }) => setPicked(name) : undefined}
        />
        <StatMethod as="h2" className="hidden pc:block" />
        <p className="mt-8 text-label font-heavy text-balance pc:hidden">{notice}</p>
        <PriceSource className="mt-2 pc:mt-6" />
      </div>
      <section
        aria-labelledby={panelTitle}
        className="hidden rounded-tl-lg bg-panel pt-16 pr-gutter pb-6 pl-18 pc:block"
      >
        {/* 아래쪽 유형을 누르고 다시 올라가지 않게 따라온다 */}
        <div className="sticky top-6">
          <h2 id={panelTitle} aria-live="polite" className="text-title font-heavy text-balance">
            {selected.name}
          </h2>
          <PeriodBars
            windows={windowsOf(selected, choice.market)}
            scale={scaleOf(types)}
            win={choice.win}
            onSelect={(win) => choose({ win })}
          />
          <TypeHelp key={selected.name} typeName={selected.name} onPanel />
          <p className="mt-10 text-label font-heavy text-balance">{notice}</p>
        </div>
      </section>
    </main>
  );
}
