import { cache } from 'react';
import { fetchDisclosureDetail } from './disclosure-detail';
import { serverBackendUrl } from './server-backend-url';

const CACHE_SECONDS = 300;
const TIMEOUT_MS = 5_000;
const RETRY_TIMEOUT_MS = 2_000;
const RCEPT_NO = /^[0-9]{14}$/;

/** 제목과 본문이 한 번만 부르게 묶는다. 접수번호가 아니거나 없는 공시면 null (REQ-WEB-12) */
export const loadDisclosureDetail = cache(async (rceptNo: string) => {
  if (!RCEPT_NO.test(rceptNo)) return null;
  const target = { baseUrl: serverBackendUrl(), rceptNo };

  const first = await fetchDisclosureDetail(target, {
    next: { revalidate: CACHE_SECONDS },
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
  if (!first || first.settled) return first?.body ?? null;

  // Next.js는 백엔드의 no-store를 보지 않고 저장한다. 곧 바뀔 응답이면 캐시를 거치지 않고 다시 부른다
  try {
    const latest = await fetchDisclosureDetail(target, {
      cache: 'no-store',
      signal: AbortSignal.timeout(RETRY_TIMEOUT_MS),
    });
    return latest?.body ?? null;
  } catch (error) {
    console.error(error);
    return first.body;
  }
});
