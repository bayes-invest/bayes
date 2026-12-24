import type { Metadata } from 'next';
import { connection } from 'next/server';
import { DisclosureFeed } from '@/components/disclosure-feed';
import { ListHead } from '@/components/list-head';
import { LoadFailure } from '@/components/load-failure';
import { SiteFooter } from '@/components/site-footer';
import { SiteHeader } from '@/components/site-header';
import { loadClosures, loadTodayDisclosures } from '@/lib/today-disclosures';

export const metadata: Metadata = { title: '주요 공시 - Bayes' };

export default async function HomePage() {
  await connection();
  const response = await loadTodayDisclosures(new Date());
  const closures =
    response?.data.items.length === 0 ? await loadClosures(response.data.date) : null;

  return (
    <div className="flex min-h-dvh flex-col bg-panel-strong">
      <SiteHeader />
      <main className="flex flex-1 flex-col">
        {response ? (
          <DisclosureFeed initial={response.data} initialClosures={closures} />
        ) : (
          <>
            <ListHead />
            <LoadFailure />
          </>
        )}
      </main>
      <SiteFooter disclaimer={response?.meta.disclaimer} />
    </div>
  );
}
