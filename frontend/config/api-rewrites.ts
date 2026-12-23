export type ApiRewrite = { source: string; destination: string };

/** 브라우저는 같은 출처의 /api/*만 부른다. 그 밖의 백엔드 경로(/actuator 등)는 넘기지 않는다. */
export function apiRewrites(backendUrl: string): ApiRewrite[] {
  return [{ source: '/api/:path*', destination: `${backendUrl}/api/:path*` }];
}
