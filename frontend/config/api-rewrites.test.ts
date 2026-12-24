import { describe, expect, it } from 'vitest';
import { apiRewrites } from './api-rewrites';

describe('REQ-WEB-25 같은 출처 /api/*를 백엔드로 넘긴다', () => {
  it('/api 아래 경로 하나만 백엔드의 같은 경로로 넘긴다', () => {
    expect(apiRewrites('https://api.example.test')).toEqual([
      { source: '/api/:path*', destination: 'https://api.example.test/api/:path*' },
    ]);
  });
});
