'use client';

import type { CSSProperties, ReactNode } from 'react';
import { barOf, type BarScale } from '@/lib/bar-scale';
import { type StatWindow, WINDOW_NAMES } from '@/lib/disclosure-detail';
import type { PeriodStat } from '@/lib/stat-list';
import styles from './period-bars.module.css';
import { SignedText } from './signed-text';

export type PeriodBarsProps = {
  windows: PeriodStat[];
  /** 모든 유형, 시장, 기간을 담은 눈금 */
  scale: BarScale;
  win: StatWindow;
  onSelect: (win: StatWindow) => void;
};

const ALL_MARKET = '전체 시장 기준';

/** 눈금 위의 자리와 길이를 period-bars.module.css에 넘긴다 */
const place = (start: number, length = 0) =>
  ({ '--at': start, '--length': length }) as CSSProperties;

/** 네 기간의 기준이 같으면 막대, 섞이면 표만 보인다 (REQ-WEB-41) */
export function PeriodBars(props: PeriodBarsProps): ReactNode {
  const { windows, win } = props;
  const replaced = windows.filter(({ allMarketBasis }) => allMarketBasis).length;
  const selected = windows.find((window) => window.win === win);

  return (
    <div className="tabular-nums">
      {replaced > 0 && replaced < windows.length ? (
        <PeriodTable {...props} />
      ) : (
        <>
          {/* 줄이 생기고 사라져도 막대가 밀리지 않게 자리를 늘 둔다 */}
          <div className="flex h-7 items-end pb-1.5 text-label leading-none font-medium text-ink-secondary">
            {replaced > 0 && <p>{ALL_MARKET}</p>}
          </div>
          <Bars {...props} />
        </>
      )}
      {selected && (
        <p className="mt-5 text-label text-pretty">
          <b className="mr-1 font-bold">중앙값</b>{' '}
          {`${selected.sampleText}을 크기 순서로 세웠을 때 한가운데 값이에요.`}
        </p>
      )}
    </div>
  );
}

/** 이름과 숫자는 막대 길이와 상관없이 제자리에 둔다. 표를 겸하므로 숫자를 따로 적은 표를 두지 않는다 (REQ-WEB-16) */
function Bars({ windows, scale, win, onSelect }: PeriodBarsProps) {
  const zero = place(barOf(0, scale).start);
  const selectedIndex = windows.findIndex((window) => window.win === win);

  return (
    <div className={styles.bars}>
      <p aria-hidden="true" className={`text-note font-medium text-ink-secondary ${styles.zero}`}>
        <span style={zero}>공시 전 주가 0%</span>
      </p>
      <div className={styles.rows}>
        <span
          aria-hidden="true"
          className={`rounded-sm bg-page ${styles.band}`}
          style={{ transform: `translateY(${selectedIndex * 100}%)` }}
        />
        {/* 숨긴 caption을 두면 크롬이 첫 줄의 칸 너비를 무시한다 */}
        <table aria-label="기간별 평균과 중앙값">
          <tbody>
            {windows.map((window) => (
              <tr key={window.win}>
                <th
                  scope="row"
                  className={`text-left text-label leading-[1.35] ${window.win === win ? 'font-heavy' : 'font-medium'}`}
                >
                  <PeriodButton window={window} selected={window.win === win} onSelect={onSelect} />
                  <span className="block text-note leading-[1.35] font-medium text-ink-secondary">
                    {window.sampleText}
                  </span>
                </th>
                <td>
                  <div className={styles.plot}>
                    <span aria-hidden="true" className={`bg-ink ${styles.axis}`} style={zero} />
                    <Bar
                      name="평균"
                      text={window.meanText}
                      position={barOf(window.mean, scale)}
                      fell={window.mean < 0}
                      color="bg-brand"
                    />
                    <Bar
                      name="중앙값"
                      text={window.medianText}
                      position={barOf(window.median, scale)}
                      fell={window.median < 0}
                      color="bg-median"
                    />
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

type PeriodButtonProps = {
  window: PeriodStat;
  selected: boolean;
  onSelect: (win: StatWindow) => void;
};

/** 줄 전체를 누를 수 있다 */
function PeriodButton({ window, selected, onSelect }: PeriodButtonProps) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      onClick={() => onSelect(window.win)}
      className={`cursor-pointer text-left ${styles.pick}`}
    >
      {WINDOW_NAMES[window.win]}
    </button>
  );
}

type BarProps = {
  name: string;
  text: string;
  position: { start: number; length: number };
  fell: boolean;
  color: string;
};

function Bar({ name, text, position, fell, color }: BarProps) {
  return (
    <div className={styles.line}>
      <span className="text-note font-medium text-ink-secondary">{name}</span>{' '}
      {position.length > 0 && (
        <span
          aria-hidden="true"
          className={`${color} ${styles.bar} ${fell ? styles.fall : ''}`}
          style={place(position.start, position.length)}
        />
      )}
      <b className={`font-heavy ${styles.value}`}>
        <SignedText text={text} />
      </b>{' '}
    </div>
  );
}

function PeriodTable({ windows, win, onSelect }: PeriodBarsProps) {
  return (
    <>
      <p className="mt-5 font-medium text-pretty">기간마다 기준이 달라 표로만 보여드려요.</p>
      <table className={`mt-3 w-full text-label ${styles.table}`}>
        <caption className="sr-only">기간별 평균, 중앙값, 공시 건수</caption>
        <thead className="text-note text-ink-secondary">
          <tr>
            {['기간', '평균', '중앙값', '공시'].map((name) => (
              <th key={name} scope="col" className="font-medium">
                {name}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {windows.map((window) => (
            <tr key={window.win} className={window.win === win ? 'bg-page' : ''}>
              <th scope="row" className={window.win === win ? 'font-heavy' : 'font-medium'}>
                <PeriodButton window={window} selected={window.win === win} onSelect={onSelect} />
                {window.allMarketBasis && (
                  <span className="block text-note font-medium text-ink-secondary">
                    {ALL_MARKET}
                  </span>
                )}
              </th>
              <td className="font-heavy">
                <SignedText text={window.meanText} />
              </td>
              <td className="font-heavy">
                <SignedText text={window.medianText} />
              </td>
              <td className="font-medium text-ink-secondary">{window.sampleText}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
