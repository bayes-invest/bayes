import type { ReactNode } from 'react';
import styles from './help.module.css';

type Props = { title: string; onPanel?: boolean; children: ReactNode };

/** 누르면 그 자리에서 열리는 설명. 옅은 판 위에서는 onPanel로 바탕을 바꾼다 */
export function Help({ title, onPanel = false, children }: Props) {
  const button = onPanel
    ? 'bg-panel-strong hover:bg-panel-strong-pressed active:bg-dot-muted'
    : 'bg-panel hover:bg-panel-pressed active:bg-panel-strong-pressed';
  return (
    <details className={`mt-4 ${styles.help}`}>
      <summary
        className={`inline-flex min-h-11 cursor-pointer list-none items-center gap-1 rounded-sm px-5 py-2 text-label font-bold text-brand transition-colors duration-150 active:duration-0 ${button}`}
      >
        {title}
        <svg
          viewBox="0 0 16 16"
          aria-hidden="true"
          className="size-4 fill-none stroke-current stroke-2 [stroke-linecap:round] [stroke-linejoin:round]"
        >
          <path d="m4 6 4 4 4-4" />
        </svg>
      </summary>
      <div
        className={`mt-2 rounded-md px-5 py-4 text-label text-pretty ${onPanel ? 'bg-page' : 'bg-panel'}`}
      >
        {children}
      </div>
    </details>
  );
}
