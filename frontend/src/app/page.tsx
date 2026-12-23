import type { Metadata } from 'next';
import { connection } from 'next/server';
import { DisclosureFeed } from '@/components/disclosure-feed';
import { LoadFailure } from '@/components/load-failure';
import { SiteFooter } from '@/components/site-footer';
import { SiteHeader } from '@/components/site-header';
import { loadTodayDisclosures } from '@/lib/today-disclosures';

export const metadata: Metadata = { title: '주요 공시 - Bayes' };

export default async function HomePage() {
  await connection();
  const response = await loadTodayDisclosures(new Date());

  return (
    <div className="min-h-dvh bg-card">
      <SiteHeader />
      <main className="mx-auto max-w-160 px-4 py-6">
        <h1 className="text-2xl font-bold">주요 공시</h1>
        {response ? <DisclosureFeed initial={response.data} /> : <LoadFailure />}
      </main>
      <SiteFooter disclaimer={response?.meta.disclaimer} />
    </div>
  );
}
