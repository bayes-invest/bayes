import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { findMockImports } from './mock-guard';

let root: string;

beforeEach(() => {
  root = mkdtempSync(join(tmpdir(), 'mock-guard-'));
  파일('tsconfig.json', JSON.stringify({ compilerOptions: { paths: { '@/*': ['./src/*'] } } }));
  파일('src/mocks/stats.ts', 'export const stats = {};');
  파일('src/mocks/stats.json', '{}');
});

afterEach(() => rmSync(root, { recursive: true, force: true }));

function 파일(path: string, content: string) {
  const full = join(root, path);
  mkdirSync(dirname(full), { recursive: true });
  writeFileSync(full, content);
}

const 검사 = () => findMockImports(join(root, 'src'));

describe('REQ-WEB-35 화면 코드의 목업 import를 찾는다', () => {
  it.each([
    ['별칭', "import { stats } from '@/mocks/stats';", '@/mocks/stats'],
    ['상대 경로', "import { stats } from '../mocks/stats';", '../mocks/stats'],
    [
      '다른 폴더를 거친 상대 경로',
      "import { stats } from '../app/../mocks/stats';",
      '../app/../mocks/stats',
    ],
    ['값 없는 import', "import '@/mocks/stats';", '@/mocks/stats'],
    ['재수출', "export { stats } from '@/mocks/stats';", '@/mocks/stats'],
    ['전체 재수출', "export * from '@/mocks/stats';", '@/mocks/stats'],
    ['import()', "export const load = () => import('@/mocks/stats');", '@/mocks/stats'],
    ['require', "const { stats } = require('@/mocks/stats');", '@/mocks/stats'],
    ['JSON', "import stats from '@/mocks/stats.json';", '@/mocks/stats.json'],
  ])('%s', (_name, code, specifier) => {
    파일('src/app/page.tsx', code);
    expect(검사()).toEqual([{ file: 'app/page.tsx', specifier }]);
  });

  it('여러 파일의 목업 import를 모두 알린다', () => {
    파일('src/app/page.tsx', "import '@/mocks/stats';");
    파일('src/lib/api.ts', "import '../mocks/stats';");
    expect(검사()).toHaveLength(2);
  });
});

describe('REQ-WEB-35 허용하는 경우는 잡지 않는다', () => {
  it('목업을 쓰지 않는 화면 코드', () => {
    파일('src/lib/api.ts', 'export const api = {};');
    파일('src/app/page.tsx', "import { api } from '@/lib/api';\nimport Link from 'next/link';");
    expect(검사()).toEqual([]);
  });

  it.each(['src/app/page.test.tsx', 'src/app/page.spec.ts', 'src/app/__tests__/page.tsx'])(
    '테스트 파일 %s',
    (path) => {
      파일(path, "import '@/mocks/stats';");
      expect(검사()).toEqual([]);
    },
  );

  it('목업끼리의 import', () => {
    파일('src/mocks/server.ts', "import './stats';");
    expect(검사()).toEqual([]);
  });

  it('이름이 mocks로 시작하는 다른 폴더', () => {
    파일('src/mocks-guide/index.ts', 'export const guide = 1;');
    파일('src/app/page.tsx', "import '@/mocks-guide';");
    expect(검사()).toEqual([]);
  });

  it('주석과 문자열에 적힌 목업 경로', () => {
    파일('src/app/page.tsx', "// import '@/mocks/stats'\nexport const text = '@/mocks/stats';");
    expect(검사()).toEqual([]);
  });
});
