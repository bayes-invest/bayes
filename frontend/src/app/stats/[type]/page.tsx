import type { Metadata } from 'next';
import { redirect } from 'next/navigation';
import { SiteFooter } from '@/components/site-footer';
import { SiteHeader } from '@/components/site-header';
import { StatFailure } from '@/components/stat-failure';
import { StatType } from '@/components/stat-type';
import { loadStatList } from '@/lib/load-stat-list';
import { scaleOf, type TypeStats } from '@/lib/stat-list';

type Props = {
  params: Promise<{ type: string }>;
  searchParams: Promise<{ sub?: string | string[] }>;
};

async function findStats(types: TypeStats[], { params, searchParams }: Props) {
  const { type } = await params;
  const { sub = null } = await searchParams;
  return types.find((each) => each.type === type && each.sub === sub);
}

export async function generateMetadata(props: Props): Promise<Metadata> {
  const response = await loadStatList();
  const stats = await findStats(response?.data.types ?? [], props);
  return { title: stats ? `${stats.name} 통계 - Bayes` : '통계 - Bayes' };
}

export default async function StatTypePage(props: Props) {
  const response = await loadStatList();
  const stats = await findStats(response?.data.types ?? [], props);
  // 표본이 줄면 어제 있던 유형도 빠질 수 있다
  if (response && !stats) redirect('/stats');

  return (
    <div className="flex min-h-dvh flex-col">
      <SiteHeader menu="stats" />
      {response && stats ? (
        <StatType
          key={stats.name}
          stats={stats}
          scale={scaleOf(response.data.types)}
          notice={response.data.statNotice}
        />
      ) : (
        <StatFailure />
      )}
      <SiteFooter disclaimer={response?.meta.disclaimer} />
    </div>
  );
}
