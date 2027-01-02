'use client';

import type { ReactNode } from 'react';
import type { TypeStats } from '@/lib/stat-list';

export type StatBoardProps = {
  types: TypeStats[];
  /** API가 준 통계 고지 */
  notice?: string | null;
};

/** 면책이나 통계 고지를 받지 못하면 그리지 않는다 (REQ-DIS-15) */
export function StatBoard(props: StatBoardProps): ReactNode {
  throw new Error(`not implemented: ${props.types.length}`);
}
