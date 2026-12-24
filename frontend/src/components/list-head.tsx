import type { ReactNode } from 'react';

export function ListHead({ dateText, children }: { dateText?: string; children?: ReactNode }) {
  return (
    <div className="px-gutter pt-4 pb-7 pc:grid pc:grid-cols-[20rem_minmax(0,1fr)] pc:items-end pc:gap-18 pc:pt-8 pc:pb-10">
      <div>
        <h1 className="text-name font-heavy">주요 공시</h1>
        {dateText && <p className="mt-2 text-label text-ink-secondary tabular-nums">{dateText}</p>}
      </div>
      {children}
    </div>
  );
}
