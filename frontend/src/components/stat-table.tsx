import Link from 'next/link';
import type { MouseEvent } from 'react';
import { type StatChoice, statHref, type TypeStats, windowsOf } from '@/lib/stat-list';
import { SignedText } from './signed-text';
import styles from './stat-table.module.css';

type Props = {
  types: TypeStats[];
  choice: StatChoice;
  /** 오른쪽 판에 보이는 유형. 판이 없으면 null */
  selected: TypeStats | null;
  /** 있으면 유형 화면으로 옮기지 않고 부른다 */
  onPick?: (type: TypeStats) => void;
};

/** 유형마다 고른 시장과 기간의 평균과 중앙값 (REQ-WEB-05) */
export function StatTable({ types, choice, selected, onPick }: Props) {
  const pick = (event: MouseEvent, type: TypeStats) => {
    const opensElsewhere = event.metaKey || event.ctrlKey || event.shiftKey || event.altKey;
    if (!onPick || opensElsewhere) return;
    event.preventDefault();
    onPick(type);
  };

  return (
    <div className={styles.box}>
      <table className="w-full table-fixed border-collapse tabular-nums">
        <caption className="sr-only">공시 유형별 평균과 중앙값</caption>
        <thead className="text-note text-ink-secondary">
          <tr>
            {['공시 유형', '평균', '중앙값'].map((name) => (
              <th key={name} scope="col" className="font-medium">
                {name}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {types.map((type) => {
            const stat = windowsOf(type, choice.market).find(({ win }) => win === choice.win);
            if (!stat) return null;
            const current = type === selected;
            return (
              <tr
                key={type.name}
                className={`transition-colors duration-150 hover:bg-panel active:bg-panel-pressed ${current ? 'bg-panel' : ''}`}
              >
                <th scope="row" className="text-body">
                  <Link
                    href={statHref(type, choice)}
                    prefetch={false}
                    aria-current={current || undefined}
                    onClick={(event) => pick(event, type)}
                    className={`leading-[1.4] font-heavy after:absolute after:inset-0 after:z-1 focus-visible:outline-none focus-visible:after:outline-2 focus-visible:after:-outline-offset-2 focus-visible:after:outline-brand ${current ? 'text-brand' : ''} ${styles.name}`}
                  >
                    {type.name}
                  </Link>
                  <span className="block text-note leading-normal font-medium text-ink-secondary">
                    {stat.sampleText}
                    {stat.allMarketBasis && ', 전체 시장 기준'}
                  </span>
                </th>
                <td className="font-heavy">
                  <SignedText text={stat.meanText} />
                </td>
                <td className="font-heavy">
                  <SignedText text={stat.medianText} />
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
