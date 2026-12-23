import { readdirSync, readFileSync } from 'node:fs';
import { dirname, join, relative, resolve, sep } from 'node:path';
import ts from 'typescript';

export type MockImport = { file: string; specifier: string };

const CODE = /\.[cm]?[jt]sx?$/;
const TEST = /(\.test\.|\.spec\.|(^|\/)__tests__\/)/;

/** 목업(src/mocks)과 테스트를 뺀 파일에서 목업을 불러오는 곳을 찾는다. 경로가 변수인 import(x)는 찾지 못한다. */
export function findMockImports(srcDir: string): MockImport[] {
  const src = resolve(srcDir);
  const mocks = join(src, 'mocks');
  const options = compilerOptions(src);
  const found: MockImport[] = [];

  for (const entry of readdirSync(src, { recursive: true, encoding: 'utf8' })) {
    const file = entry.split(sep).join('/');
    const path = join(src, entry);
    if (!CODE.test(file) || TEST.test(file) || isInside(mocks, path)) continue;
    for (const specifier of specifiers(path)) {
      if (targets(specifier, path, options).some((target) => isInside(mocks, target))) {
        found.push({ file, specifier });
      }
    }
  }
  return found;
}

function compilerOptions(src: string): ts.CompilerOptions {
  const configPath = ts.findConfigFile(src, ts.sys.fileExists);
  if (!configPath) throw new Error(`tsconfig.json을 찾지 못했습니다: ${src}`);
  const { config, error } = ts.readConfigFile(configPath, ts.sys.readFile);
  if (error) throw new Error(ts.flattenDiagnosticMessageText(error.messageText, '\n'));
  const { options } = ts.parseJsonConfigFileContent(config, ts.sys, dirname(configPath));
  return {
    ...options,
    module: ts.ModuleKind.ESNext,
    moduleResolution: ts.ModuleResolutionKind.Bundler,
    resolveJsonModule: true,
    allowJs: true,
  };
}

function specifiers(path: string): string[] {
  const source = ts.createSourceFile(path, readFileSync(path, 'utf8'), ts.ScriptTarget.Latest);
  const result: string[] = [];
  const visit = (node: ts.Node) => {
    let target: ts.Node | undefined;
    if (ts.isImportDeclaration(node) || ts.isExportDeclaration(node)) {
      target = node.moduleSpecifier;
    } else if (ts.isExternalModuleReference(node)) {
      target = node.expression;
    } else if (ts.isCallExpression(node) && isLoader(node.expression)) {
      target = node.arguments[0];
    }
    if (target && ts.isStringLiteralLike(target)) result.push(target.text);
    ts.forEachChild(node, visit);
  };
  visit(source);
  return result;
}

function isLoader(callee: ts.Expression): boolean {
  return (
    callee.kind === ts.SyntaxKind.ImportKeyword ||
    (ts.isIdentifier(callee) && callee.text === 'require')
  );
}

/** 해석기가 못 찾는 파일(svg 등)도 놓치지 않게 상대 경로는 그대로 풀어 함께 본다. */
function targets(specifier: string, from: string, options: ts.CompilerOptions): string[] {
  const resolved = ts.resolveModuleName(specifier, from, options, ts.sys).resolvedModule;
  const result = resolved ? [resolve(resolved.resolvedFileName)] : [];
  if (specifier.startsWith('.')) result.push(resolve(dirname(from), specifier));
  return result;
}

function isInside(dir: string, path: string): boolean {
  const rel = relative(dir, path);
  return rel === '' || (rel !== '..' && !rel.startsWith(`..${sep}`) && !/^[a-z]:/i.test(rel));
}
