'use client';

import { useRouter } from 'next/navigation';
import { useRefresh } from '@/lib/use-refresh';
import { DisclosurePaper } from './disclosure-paper';

/** 서버가 목록을 다시 읽을 때까지 페이지를 새로 그린다. 면책 문구도 그때 함께 온다. */
export function LoadFailure() {
  const { refresh } = useRouter();
  useRefresh(refresh);

  return (
    <main className="flex-1 pc:pb-16">
      <div className="relative min-h-30 overflow-hidden bg-panel px-gutter pt-4 pc:min-h-0 pc:bg-transparent pc:pt-16">
        <h1 className="text-name font-heavy">주요 공시</h1>
        <DisclosurePaper
          broken
          className="absolute top-5.5 right-[calc(var(--spacing-gutter)+2px)] h-33 w-27 max-[19.9em]:hidden pc:hidden"
        />
      </div>
      <div className="px-gutter pt-7 pb-12 pc:mx-gutter pc:mt-9 pc:flex pc:h-70 pc:items-center pc:justify-between pc:overflow-hidden pc:rounded-lg pc:bg-panel pc:py-0 pc:pr-15 pc:pl-12">
        <div>
          <h2 className="text-title font-heavy text-balance">공시 목록을 불러오지 못했어요</h2>
          <p className="mt-2 text-label font-medium text-ink-secondary">
            잠시 뒤 다시 확인해 주세요
          </p>
        </div>
        <DisclosurePaper broken className="hidden w-56 flex-none self-start pc:mt-11 pc:block" />
      </div>
    </main>
  );
}
