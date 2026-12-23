import {
  PHASE_DEVELOPMENT_SERVER,
  PHASE_PRODUCTION_BUILD,
  PHASE_PRODUCTION_SERVER,
} from 'next/constants';
import { describe, expect, it } from 'vitest';
import { apiRewrites, resolveBackendUrl } from './backend-url';

describe('REQ-WEB-25 같은 출처 /api/*를 백엔드로 넘긴다', () => {
  it('/api 아래 경로 하나만 백엔드의 같은 경로로 넘긴다', () => {
    expect(apiRewrites('https://api.example.test')).toEqual([
      { source: '/api/:path*', destination: 'https://api.example.test/api/:path*' },
    ]);
  });
});

describe('REQ-WEB-25 백엔드 주소 결정', () => {
  it('개발 서버는 BACKEND_URL이 없으면 로컬 백엔드를 쓴다', () => {
    expect(resolveBackendUrl({}, PHASE_DEVELOPMENT_SERVER)).toBe('http://localhost:8080');
  });

  it.each([PHASE_DEVELOPMENT_SERVER, PHASE_PRODUCTION_BUILD, PHASE_PRODUCTION_SERVER])(
    '%s에서 BACKEND_URL이 있으면 그 값을 쓴다',
    (phase) => {
      const env = { BACKEND_URL: 'https://api.example.test' };
      expect(resolveBackendUrl(env, phase)).toBe('https://api.example.test');
    },
  );

  it('주소 끝의 슬래시를 지운다', () => {
    const env = { BACKEND_URL: 'https://api.example.test/' };
    expect(resolveBackendUrl(env, PHASE_PRODUCTION_BUILD)).toBe('https://api.example.test');
  });

  it.each([PHASE_PRODUCTION_BUILD, PHASE_PRODUCTION_SERVER])(
    '%s에서 BACKEND_URL이 없거나 비어 있으면 실패한다',
    (phase) => {
      expect(() => resolveBackendUrl({}, phase)).toThrow(/BACKEND_URL/);
      expect(() => resolveBackendUrl({ BACKEND_URL: ' ' }, phase)).toThrow(/BACKEND_URL/);
    },
  );

  it.each(['api.example.test', 'ftp://api.example.test', '/api'])(
    'http(s) 주소가 아닌 %s는 개발과 운영 모두 실패한다',
    (value) => {
      const env = { BACKEND_URL: value };
      expect(() => resolveBackendUrl(env, PHASE_DEVELOPMENT_SERVER)).toThrow(/BACKEND_URL/);
      expect(() => resolveBackendUrl(env, PHASE_PRODUCTION_BUILD)).toThrow(/BACKEND_URL/);
    },
  );
});
