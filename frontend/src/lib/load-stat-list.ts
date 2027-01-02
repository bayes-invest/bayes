import { cache } from 'react';
import type { ApiResponse } from './disclosures';
import { serverBackendUrl } from './server-backend-url';
import type { StatList } from './stat-list';

const CACHE_SECONDS = 3_600;
const TIMEOUT_MS = 5_000;

/** 면책이나 통계 고지가 비면 통계를 보일 수 없어 실패로 본다 (REQ-DIS-15). 실패하면 null */
export const loadStatList = cache(async (): Promise<ApiResponse<StatList> | null> => {
  try {
    const response = await fetch(`${serverBackendUrl()}/api/stats`, {
      next: { revalidate: CACHE_SECONDS },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    if (!response.ok) throw new Error(`통계 응답 ${response.status}`);
    const body: ApiResponse<StatList> = await response.json();
    if (!body.meta.disclaimer || !body.data.statNotice)
      throw new Error('면책이나 통계 고지가 없음');
    return body;
  } catch (error) {
    console.error('통계를 읽지 못함', error);
    return null;
  }
});
