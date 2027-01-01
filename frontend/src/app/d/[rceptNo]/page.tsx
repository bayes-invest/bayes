import type { Metadata } from 'next';
import { notFound } from 'next/navigation';
import { DisclosureSummary } from '@/components/disclosure-summary';
import { SiteFooter } from '@/components/site-footer';
import { SiteHeader } from '@/components/site-header';
import { StatSection } from '@/components/stat-section';
import { loadDisclosureDetail } from '@/lib/load-disclosure-detail';

type Props = { params: Promise<{ rceptNo: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { data } = (await loadDisclosureDetail((await params).rceptNo)) ?? notFound();
  return {
    title: `${data.corpName} ${data.typeName} 공시 요약`,
    description: data.facts.map(({ label, text }) => `${label} ${text}`).join(', ') || undefined,
  };
}

export default async function DisclosurePage({ params }: Props) {
  const { data, meta } = (await loadDisclosureDetail((await params).rceptNo)) ?? notFound();

  return (
    <div className="flex min-h-dvh flex-col">
      <SiteHeader />
      <main className="flex flex-1 flex-col pc:grid pc:grid-cols-2">
        <DisclosureSummary detail={data} />
        <StatSection
          typeName={data.typeName}
          stats={data.stats}
          notice={meta.disclaimer ? data.statNotice : null}
        />
      </main>
      <SiteFooter disclaimer={meta.disclaimer} onPanel />
    </div>
  );
}
