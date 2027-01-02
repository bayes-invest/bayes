'use client';

import { type ReactNode, useId, useState } from 'react';
import type { DetailStats, StatMeasure, StatWindow, WindowStat } from '@/lib/disclosure-detail';
import { FitText } from './fit-text';
import { Help } from './help';
import { StatDistribution } from './stat-distribution';
import styles from './stat-section.module.css';

const DEFAULT_WINDOW: StatWindow = 5;
const WINDOW_NAMES: Record<StatWindow, string> = {
  0: '당일',
  1: '1일 뒤',
  5: '5일 뒤',
  20: '20일 뒤',
};

export type StatSectionProps = {
  /** 상세 화면의 유형 이름 */
  typeName: string;
  /** 통계를 불러오지 못했으면 null */
  stats: DetailStats | null;
  /** API가 준 통계 고지 */
  notice?: string | null;
};

/** 면책이나 통계 고지를 받지 못하면 그리지 않는다 (REQ-DIS-15) */
export function StatSection({ typeName, stats, notice }: StatSectionProps) {
  if (!notice) return null;
  return (
    <section className="flex-1 rounded-t-lg bg-panel px-gutter py-12 pc:rounded-tr-none pc:py-16 pc:pl-18">
      {stats && stats.reason === null ? (
        <Stats typeName={typeName} windows={stats.windows} notice={notice} />
      ) : (
        <NoStats typeName={typeName} stats={stats} />
      )}
    </section>
  );
}

function NoStats({ typeName, stats }: Pick<StatSectionProps, 'typeName' | 'stats'>) {
  return (
    <>
      <Title>{stats ? '과거 통계가 없어요' : '과거 통계를 불러오지 못했어요'}</Title>
      <div className="mt-4 max-w-[30em] text-body">
        <NoStatReason typeName={typeName} stats={stats} />
      </div>
    </>
  );
}

function Title({ children }: { children: ReactNode }) {
  return <h2 className="text-title font-heavy text-balance">{children}</h2>;
}

function NoStatReason({ typeName, stats }: Pick<StatSectionProps, 'typeName' | 'stats'>) {
  switch (stats?.reason) {
    case 'SMALL_SAMPLE': {
      const sampleText = stats.windows.find(({ win }) => win === DEFAULT_WINDOW)?.sampleText;
      return <SmallSample typeName={typeName} sampleText={sampleText ?? ''} />;
    }
    case 'MIXED':
      return (
        <>
          <p>배정 방식을 하나로 정할 수 없는 유상증자예요.</p>
          <p className="mt-2 font-medium text-ink-secondary">
            통계는 배정 방식마다 따로 모으고 있어, 이 공시와 비교할 통계가 없어요.
          </p>
        </>
      );
    case 'UNREAD':
      return <p>공시 내용을 정확히 읽지 못해, 비교할 과거 공시를 고르지 못했어요.</p>;
    default:
      return <p>잠시 뒤 다시 확인해 주세요.</p>;
  }
}

function SmallSample({ typeName, sampleText }: { typeName: string; sampleText: string }) {
  return (
    <>
      <p>{`비교할 수 있는 과거 ${typeName} 공시가 ${sampleText}뿐이에요.`}</p>
      <p className="mt-2 font-medium text-ink-secondary">통계는 30건부터 보여드려요.</p>
    </>
  );
}

type StatsProps = { typeName: string; windows: WindowStat[]; notice: string };

function Stats({ typeName, windows, notice }: StatsProps) {
  const [win, setWin] = useState<StatWindow>(DEFAULT_WINDOW);
  const [marketRelative, setMarketRelative] = useState(false);
  const current = windows.find((window) => window.win === win);
  const measure = marketRelative ? current?.marketRelative : current?.priceChange;

  return (
    <>
      <Title>
        {`과거 ${typeName} 공시,`}
        <br />그 뒤 주가는 어땠나요?
      </Title>
      <Basis windows={windows} current={current} />
      <PeriodTabs windows={windows} selected={win} onSelect={setWin} />
      <div className="mt-6 text-body" aria-live="polite">
        {measure ? (
          <Figures measure={measure} marketRelative={marketRelative} />
        ) : (
          <SmallSample typeName={typeName} sampleText={current?.sampleText ?? ''} />
        )}
      </div>
      {current && measure && (
        <>
          <label className="mt-4 flex min-h-11 cursor-pointer items-center justify-between gap-4 text-body font-medium">
            시장 대비
            <input
              type="checkbox"
              role="switch"
              checked={marketRelative}
              onChange={(event) => setMarketRelative(event.target.checked)}
              className={styles.switch}
            />
          </label>
          <ReadingHelp sampleText={current.sampleText} />
          <StatDistribution
            bins={measure.bins}
            fullest={fullestBin(windows)}
            marketRelative={marketRelative}
          />
        </>
      )}
      <p className="mt-8 text-label font-heavy text-balance pc:mt-10">{notice}</p>
      <PriceSource />
    </>
  );
}

/** 모든 기간과 시장 대비를 통틀어 가장 많은 구간. 무엇을 골라도 같은 길이의 막대가 같은 건수를 뜻한다 */
function fullestBin(windows: WindowStat[]) {
  return windows
    .flatMap(({ priceChange, marketRelative }) => [priceChange, marketRelative])
    .flatMap((measure) => measure?.bins ?? [])
    .reduce((most, bin) => (bin.count > most.count ? bin : most));
}

const sampleLine = ({ periodText, sampleText }: WindowStat) =>
  periodText && `${periodText} 공시 ${sampleText}을 모았어요`;
const marketLine = ({ allMarketBasis }: WindowStat) => allMarketBasis && '전체 시장 기준';

/** 기간을 바꿔도 탭이 움직이지 않게, 보이지 않는 글자로 모든 기간의 높이를 같은 칸에 겹쳐 둔다 */
function Basis({ windows, current }: { windows: WindowStat[]; current?: WindowStat }) {
  return (
    <div className="mt-2 grid text-label font-medium text-ink-secondary tabular-nums *:[grid-area:1/1]">
      {windows.map((window) => (
        <div key={window.win} aria-hidden="true" className="invisible">
          {[sampleLine(window), marketLine(window)].map(
            (line) =>
              line && (
                <p key={line} data-line={line} className="before:content-[attr(data-line)]" />
              ),
          )}
        </div>
      ))}
      {current && (
        <div>
          {sampleLine(current) && <p>{sampleLine(current)}</p>}
          {marketLine(current) && <p>{marketLine(current)}</p>}
        </div>
      )}
    </div>
  );
}

type PeriodTabsProps = {
  windows: WindowStat[];
  selected: StatWindow;
  onSelect: (win: StatWindow) => void;
};

function PeriodTabs({ windows, selected, onSelect }: PeriodTabsProps) {
  const name = useId();
  return (
    <fieldset className={`relative mt-6 min-w-0 ${styles.period}`}>
      <legend className="sr-only">기간</legend>
      <div className="flex flex-wrap border-b border-line">
        {windows.map(({ win }) => (
          <div key={win} className="contents">
            <input
              type="radio"
              name={name}
              id={`${name}-${win}`}
              checked={win === selected}
              onChange={() => onSelect(win)}
            />
            <label
              htmlFor={`${name}-${win}`}
              className="flex min-h-12 cursor-pointer items-center justify-center px-0.5 text-body font-medium whitespace-nowrap text-ink-secondary transition-colors duration-150 hover:text-brand active:rounded-t-sm active:bg-panel-strong active:text-ink active:duration-0"
            >
              {WINDOW_NAMES[win]}
            </label>
          </div>
        ))}
      </div>
    </fieldset>
  );
}

function Figures({ measure, marketRelative }: { measure: StatMeasure; marketRelative: boolean }) {
  return (
    <>
      <p>
        {marketRelative
          ? '주가 변화에서 시장 변화를 뺀 값이에요.'
          : '공시 전 마지막 종가와 비교했어요.'}
      </p>
      <dl className="mt-4 flex flex-wrap gap-4">
        <Figure name="평균" text={measure.meanText} />
        <Figure name="중앙값" text={measure.medianText} />
        <div className="flex basis-full gap-2 text-label">
          <dt className="font-medium text-ink-secondary">양(+)인 비율</dt>
          <dd className="font-heavy">{measure.positiveText}</dd>
        </div>
      </dl>
    </>
  );
}

function Figure({ name, text }: { name: string; text: string }) {
  return (
    <div className="max-w-full flex-[1_0_calc(50%-8px)]">
      <dt className="text-label font-medium text-ink-secondary">{name}</dt>
      <FitText
        as="dd"
        text={text}
        minRem={1.125}
        wrap
        className="mt-1 text-stat font-heavy whitespace-nowrap proportional-nums"
      />
    </div>
  );
}

function ReadingHelp({ sampleText }: { sampleText: string }) {
  const items = [
    ['중앙값', `${sampleText}을 크기 순서로 세웠을 때 한가운데 값이에요.`],
    [
      '양(+)인 비율',
      `${sampleText} 가운데 0보다 컸던 공시의 비율이에요. 변동이 없던 공시는 넣지 않았어요.`,
    ],
    ['상승 구간', '변동이 없던 공시도 0~5%에 함께 세었어요.'],
    ['1일, 5일, 20일', '주식시장이 열린 날만 세요.'],
  ];
  return (
    <Help title="숫자 읽는 법" onPanel>
      <dl>
        {items.map(([name, description]) => (
          <div key={name} className="not-first:mt-3">
            <dt className="font-bold">{name}</dt>
            <dd>{description}</dd>
          </div>
        ))}
      </dl>
    </Help>
  );
}

function PriceSource() {
  const link = 'underline underline-offset-3 hover:text-brand';
  return (
    <p className="mt-2 text-note font-medium text-ink-secondary">
      주가 데이터: 금융위원회{' '}
      <a className={link} href="https://www.data.go.kr/data/15094808/openapi.do">
        주식시세정보
      </a>
      ,{' '}
      <a className={link} href="https://www.data.go.kr/data/15094807/openapi.do">
        지수시세정보
      </a>{' '}
      (공공데이터포털, 공공누리 제1유형)
    </p>
  );
}
