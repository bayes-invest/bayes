import { PHASE_DEVELOPMENT_SERVER, PHASE_PRODUCTION_SERVER } from 'next/constants';
import { resolveBackendUrl } from './backend-url';
import {
  type ApiResponse,
  type DisclosureListView,
  fetchImportantDisclosures,
} from './disclosures';

const CACHE_SECONDS = 30;
const TIMEOUT_MS = 5_000;

/**
 * 서버에서 오늘의 목록을 읽는다. 실패하면 null.
 * 캐시는 만료된 값을 한 번 더 내줄 수 있어, 어제 목록이 오늘 것으로 나가지 않게 날짜를 주소에 넣는다.
 */
export async function loadTodayDisclosures(
  now: Date,
): Promise<ApiResponse<DisclosureListView> | null> {
  const phase =
    process.env.NODE_ENV === 'production' ? PHASE_PRODUCTION_SERVER : PHASE_DEVELOPMENT_SERVER;
  const baseUrl = resolveBackendUrl(process.env, phase);

  try {
    return await fetchImportantDisclosures(
      { baseUrl, date: seoulDate(now) },
      { next: { revalidate: CACHE_SECONDS }, signal: AbortSignal.timeout(TIMEOUT_MS) },
    );
  } catch (error) {
    console.error('공시 목록을 읽지 못함', error);
    return null;
  }
}

/** yyyy-MM-dd */
export function seoulDate(now: Date): string {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(now);
}
