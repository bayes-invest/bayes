import { cache } from 'react';
import { fetchDisclosureDetail } from './disclosure-detail';
import { serverBackendUrl } from './server-backend-url';

const CACHE_SECONDS = 300;
const TIMEOUT_MS = 5_000;
const RCEPT_NO = /^[0-9]{14}$/;

/** 제목과 본문이 한 번만 부르게 묶는다. 접수번호가 아니거나 없는 공시면 null (REQ-WEB-12) */
export const loadDisclosureDetail = cache(async (rceptNo: string) => {
  if (!RCEPT_NO.test(rceptNo)) return null;
  return fetchDisclosureDetail(
    { baseUrl: serverBackendUrl(), rceptNo },
    { next: { revalidate: CACHE_SECONDS }, signal: AbortSignal.timeout(TIMEOUT_MS) },
  );
});
