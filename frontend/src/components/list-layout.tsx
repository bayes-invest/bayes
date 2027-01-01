import type { ReactNode } from 'react';

type Props = {
  dateText: string;
  /** 휴대폰에서는 제목 아래 옅은 띠, PC에서는 오른쪽 판에 둔다 */
  visual?: ReactNode;
  /** 휴대폰에서는 띠 아래, PC에서는 오른쪽 판의 visual 아래에 둔다 */
  controls?: ReactNode;
  children: ReactNode;
};

/** 목록과 공시가 없는 날이 함께 쓰는 배치. 휴대폰은 위에서 아래로, PC는 왼쪽 본문과 오른쪽 옅은 판 */
export function ListLayout({ dateText, visual, controls, children }: Props) {
  return (
    <main className="flex flex-1 flex-col pc:grid pc:grid-cols-2 pc:grid-rows-[auto_1fr]">
      <div
        className={`bg-panel px-gutter pt-4 pc:bg-transparent pc:pt-16 pc:pr-18 ${visual ? '' : 'pb-7 pc:pb-0'}`}
      >
        <h1 className="text-name font-heavy">주요 공시</h1>
        <p className="mt-2 text-label font-medium text-ink-secondary tabular-nums">{dateText}</p>
      </div>
      {visual && (
        // 휴대폰에서는 상자를 없애 유형 탭이 목록 끝까지 붙어 있게 한다
        <div className="contents pc:col-start-2 pc:row-span-2 pc:row-start-1 pc:block pc:rounded-tl-lg pc:bg-panel pinned:rounded-none pinned:bg-transparent">
          <div className="contents pc:block pc:py-18 pc:pr-gutter pc:pl-18 pinned:sticky pinned:top-19 pinned:h-[min(100dvh-4.75rem,100%)] pinned:overflow-y-auto pinned:rounded-tl-lg pinned:bg-panel pinned:pb-6">
            <div className="bg-panel px-gutter py-7 pc:bg-transparent pc:p-0">{visual}</div>
            {controls}
          </div>
        </div>
      )}
      {children}
    </main>
  );
}
