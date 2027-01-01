import { PHASE_DEVELOPMENT_SERVER, PHASE_PRODUCTION_SERVER } from 'next/constants';
import { resolveBackendUrl } from './backend-url';

/** 서버 컴포넌트가 부르는 백엔드 주소 */
export function serverBackendUrl(): string {
  const phase =
    process.env.NODE_ENV === 'production' ? PHASE_PRODUCTION_SERVER : PHASE_DEVELOPMENT_SERVER;
  return resolveBackendUrl(process.env, phase);
}
