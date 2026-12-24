import { join } from 'node:path';
import type { NextConfig } from 'next';
import { PHASE_PRODUCTION_BUILD } from 'next/constants';
import { apiRewrites } from './config/api-rewrites';
import { findMockImports } from './config/mock-guard';
import { resolveBackendUrl } from './src/lib/backend-url';

export default function config(phase: string): NextConfig {
  if (phase === PHASE_PRODUCTION_BUILD) failOnMockImports();

  const backendUrl = resolveBackendUrl(process.env, phase);

  return {
    turbopack: { root: __dirname },
    rewrites: async () => apiRewrites(backendUrl),
  };
}

/** 가짜 통계가 공개 화면에 나가지 않게 한다 (REQ-WEB-35) */
function failOnMockImports() {
  const found = findMockImports(join(__dirname, 'src'));
  if (found.length === 0) return;
  const lines = found.map(({ file, specifier }) => `  src/${file} -> ${specifier}`);
  throw new Error(
    `화면 코드가 목업이나 테스트 파일, src 밖 파일을 불러옵니다 (REQ-WEB-35):\n${lines.join('\n')}`,
  );
}
