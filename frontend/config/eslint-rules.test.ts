import { fileURLToPath } from 'node:url';
import { ESLint } from 'eslint';
import { describe, expect, it } from 'vitest';

const eslint = new ESLint({ cwd: fileURLToPath(new URL('..', import.meta.url)) });

async function 오류_규칙(code: string) {
  const [result] = await eslint.lintText(code, { filePath: 'src/app/sample.tsx' });
  return result.messages.filter((m) => m.severity === 2).map((m) => m.ruleId);
}

describe('REQ-WEB-32 외부 문자열은 JSX 텍스트 바인딩으로만 출력한다', () => {
  it('dangerouslySetInnerHTML은 오류다', async () => {
    const code =
      'export const Name = ({ v }: { v: string }) => <p dangerouslySetInnerHTML={{ __html: v }} />;\n';
    expect(await 오류_규칙(code)).toEqual(['react/no-danger']);
  }, 30_000);

  it('텍스트 바인딩은 통과한다', async () => {
    const code = 'export const Name = ({ v }: { v: string }) => <p>{v}</p>;\n';
    expect(await 오류_규칙(code)).toEqual([]);
  }, 30_000);
});
