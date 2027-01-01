import type { Metadata } from 'next';
import { connection } from 'next/server';
import { DisclosureFeed } from '@/components/disclosure-feed';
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
    // 읽던 줄은 DisclosureFeed가 지킨다. 브라우저가 바닥글을 기준으로 위치를 옮기지 않게 한다
    <div className="flex min-h-dvh flex-col [overflow-anchor:none]">
      <SiteHeader pinned={response ? 'half' : 'full'} />
      {response ? (
        <DisclosureFeed initial={response.data} initialClosures={closures} />
      ) : (
        <LoadFailure />
      )}
      <SiteFooter disclaimer={response?.meta.disclaimer} />
    </div>
  );
}
