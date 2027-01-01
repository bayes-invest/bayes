import { type Closures, fetchClosures } from './closures';
import {
  type ApiResponse,
  type DisclosureListView,
  fetchImportantDisclosures,
} from './disclosures';
import { serverBackendUrl } from './server-backend-url';

const CACHE_SECONDS = 30;
const CLOSURES_CACHE_SECONDS = 300;
const TIMEOUT_MS = 5_000;

/**
 * 서버에서 오늘의 목록을 읽는다. 실패하면 null.
 * 캐시는 만료된 값을 한 번 더 내줄 수 있어, 어제 목록이 오늘 것으로 나가지 않게 날짜를 주소에 넣는다.
 */
export async function loadTodayDisclosures(
  now: Date,
): Promise<ApiResponse<DisclosureListView> | null> {
  try {
    return await fetchImportantDisclosures(
      { baseUrl: serverBackendUrl(), date: seoulDate(now) },
      { next: { revalidate: CACHE_SECONDS }, signal: AbortSignal.timeout(TIMEOUT_MS) },
    );
  } catch (error) {
    console.error('공시 목록을 읽지 못함', error);
    return null;
  }
}

/** 공시가 없는 날에 보일 이유와 휴장일. 실패하거나 휴일 자료가 없으면 null. */
export async function loadClosures(date: string): Promise<Closures | null> {
  try {
    return await fetchClosures(
      { baseUrl: serverBackendUrl(), date },
      { next: { revalidate: CLOSURES_CACHE_SECONDS }, signal: AbortSignal.timeout(TIMEOUT_MS) },
    );
  } catch (error) {
    console.error('휴장일을 읽지 못함', error);
    return null;
  }
}

/** yyyy-MM-dd */
export function seoulDate(now: Date): string {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(now);
}
