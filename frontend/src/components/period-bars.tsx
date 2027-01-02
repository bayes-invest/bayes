'use client';

import type { ReactNode } from 'react';
import type { BarScale } from '@/lib/bar-scale';
import type { StatWindow } from '@/lib/disclosure-detail';
import type { PeriodStat } from '@/lib/stat-list';

export type PeriodBarsProps = {
  windows: PeriodStat[];
  /** 모든 유형, 시장, 기간을 담은 눈금 */
  scale: BarScale;
  win: StatWindow;
  onSelect: (win: StatWindow) => void;
};

/** 네 기간의 기준이 같으면 막대, 섞이면 표만 보인다 (REQ-WEB-41) */
export function PeriodBars(props: PeriodBarsProps): ReactNode {
  throw new Error(`not implemented: ${props.win}`);
}
