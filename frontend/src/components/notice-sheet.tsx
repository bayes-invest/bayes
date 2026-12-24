import type { ReactNode } from 'react';

/** 목록 대신 안내 한 줄을 보이는 흰 판 */
export function NoticeSheet({ children }: { children: ReactNode }) {
  return (
    <p className="flex-1 rounded-t-lg bg-page px-gutter pt-8 pb-13 text-lead font-medium text-balance pc:mx-gutter pc:mb-10 pc:flex-none pc:rounded-b-lg pc:px-8 pc:pt-9 pc:pb-19">
      {children}
    </p>
  );
}
