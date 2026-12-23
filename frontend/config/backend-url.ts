import { PHASE_PRODUCTION_BUILD, PHASE_PRODUCTION_SERVER } from 'next/constants';

export type ApiRewrite = { source: string; destination: string };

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

/** 브라우저는 같은 출처의 /api/*만 부른다. 그 밖의 백엔드 경로(/actuator 등)는 넘기지 않는다. */
export function apiRewrites(backendUrl: string): ApiRewrite[] {
  return [{ source: '/api/:path*', destination: `${backendUrl}/api/:path*` }];
}
