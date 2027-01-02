'use client';

import Link from 'next/link';
import type { BarScale } from '@/lib/bar-scale';
import { statHref, statListHref, type TypeStats, windowsOf } from '@/lib/stat-list';
import { useStatChoice } from '@/lib/use-stat-choice';
import { MarketTabs } from './market-tabs';
import { PeriodBars } from './period-bars';
import { PriceSource } from './price-source';
import { StatBasis } from './stat-basis';
import { StatMethod } from './stat-method';
import { TypeHelp } from './type-help';

type Props = {
  stats: TypeStats;
  /** 목록과 같은 눈금 */
  scale: BarScale;
  notice?: string | null;
};

/** 유형 하나의 통계 (REQ-WEB-41). 통계 고지를 받지 못하면 그리지 않는다 (REQ-DIS-15) */
export function StatType({ stats, scale, notice }: Props) {
  const [choice, choose] = useStatChoice((next) => statHref(stats, next));
  if (!notice) return null;

  return (
    <main className="flex flex-1 flex-col tabular-nums pc:grid pc:grid-cols-2">
      <div className="px-gutter pt-6 pb-12 pc:pt-16 pc:pr-18 pc:pb-16">
        <Link
          href={statListHref(choice)}
          className="mb-2 inline-flex min-h-11 items-center text-label font-medium text-ink-secondary underline underline-offset-3 hover:text-brand"
        >
          통계
        </Link>
        <h1 className="text-name font-heavy text-balance">{stats.name}</h1>
        <StatBasis periodText={stats.periodText} />
        <TypeHelp typeName={stats.name} />
        <StatMethod as="h2" className="hidden pc:block" />
      </div>
      <section className="flex-1 rounded-t-lg bg-panel px-gutter py-12 pc:rounded-tr-none pc:py-16 pc:pl-18">
        <h2 className="text-title font-heavy text-balance">그 뒤 주가는 어땠나요?</h2>
        <MarketTabs selected={choice.market} onSelect={(market) => choose({ market })} />
        <PeriodBars
          windows={windowsOf(stats, choice.market)}
          scale={scale}
          win={choice.win}
          onSelect={(win) => choose({ win })}
        />
        <StatMethod as="h3" className="pc:hidden" />
        <p className="mt-8 text-label font-heavy text-balance pc:mt-10">{notice}</p>
        <PriceSource className="mt-2" />
      </section>
    </main>
  );
}
