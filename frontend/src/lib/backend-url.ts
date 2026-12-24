import { PHASE_PRODUCTION_BUILD, PHASE_PRODUCTION_SERVER } from 'next/constants';

const LOCAL_BACKEND = 'http://localhost:8080';

/** rewrites 주소는 빌드 때 고정된다. 운영에서 빠뜨리면 배포본이 localhost를 부르므로 실패시킨다. */
export function resolveBackendUrl(env: Record<string, string | undefined>, phase: string): string {
  const value = env.BACKEND_URL?.trim();
  if (!value) {
    if (phase === PHASE_PRODUCTION_BUILD || phase === PHASE_PRODUCTION_SERVER) {
      throw new Error('BACKEND_URL이 없습니다. 운영 빌드와 실행에는 백엔드 주소가 필요합니다.');
    }
    return LOCAL_BACKEND;
  }
  if (!/^https?:\/\//.test(value) || !URL.canParse(value)) {
    throw new Error('BACKEND_URL은 http:// 또는 https://로 시작하는 주소여야 합니다.');
  }
  return value.replace(/\/+$/, '');
}
