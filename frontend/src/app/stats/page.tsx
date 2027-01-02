import type { Metadata } from 'next';
import { connection } from 'next/server';
import { SiteFooter } from '@/components/site-footer';
import { SiteHeader } from '@/components/site-header';
import { StatBasis } from '@/components/stat-basis';
import { StatBoard } from '@/components/stat-board';
import { StatFailure } from '@/components/stat-failure';
import { loadStatList } from '@/lib/load-stat-list';

export const metadata: Metadata = { title: '통계 - Bayes' };

export default async function StatsPage() {
  await connection();
  const response = await loadStatList();
  const { types = [], periodText, statNotice } = response?.data ?? {};

  return (
    <div className="flex min-h-dvh flex-col">
      <SiteHeader menu="stats" />
      {types.length > 0 && periodText ? (
        <StatBoard types={types} notice={statNotice}>
          <h1 className="text-name font-heavy">통계</h1>
          <StatBasis periodText={periodText} />
        </StatBoard>
      ) : (
        <StatFailure empty={response !== null} />
      )}
      <SiteFooter disclaimer={response?.meta.disclaimer} />
    </div>
  );
}
