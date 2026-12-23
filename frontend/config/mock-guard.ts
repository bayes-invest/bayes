import { readdirSync, readFileSync } from 'node:fs';
import { dirname, join, relative, resolve, sep } from 'node:path';
import ts from 'typescript';

export type MockImport = { file: string; specifier: string };

const CODE = /\.[cm]?[jt]sx?$/;
const TEST = /(\.test\.|\.spec\.|(^|\/)__tests__\/)/;

/**
 * 화면 코드에서 목업(src/mocks)을 불러오는 곳을 찾는다. 테스트 파일과 src 밖 파일은 훑지 않으므로,
 * 그 파일을 거쳐 목업이 들어오지 않게 화면 코드가 이들을 불러오는 것도 함께 잡는다.
 * 경로가 변수인 import(x)는 찾지 못한다.
 */
export function findMockImports(srcDir: string): MockImport[] {
  const src = resolve(srcDir);
  const mocks = join(src, 'mocks');
  const { options, root } = readTsConfig(src);
  const forbidden = (target: string) => {
    if (target.split(sep).includes('node_modules')) return false;
    return (
      !isInside(src, target) || isInside(mocks, target) || TEST.test(toPosix(relative(src, target)))
    );
  };
  const found: MockImport[] = [];

  for (const entry of readdirSync(src, { recursive: true, encoding: 'utf8' })) {
    const file = toPosix(entry);
    const path = join(src, entry);
    if (!CODE.test(file) || TEST.test(file) || isInside(mocks, path)) continue;
    for (const specifier of specifiers(path)) {
      if (targets(specifier, path, options, root).some(forbidden)) {
        found.push({ file, specifier });
      }
    }
  }
  return found;
}

function readTsConfig(src: string): { options: ts.CompilerOptions; root: string } {
  const configPath = ts.findConfigFile(src, ts.sys.fileExists);
  if (!configPath) throw new Error(`tsconfig.json을 찾지 못했습니다: ${src}`);
  const { config, error } = ts.readConfigFile(configPath, ts.sys.readFile);
  if (error) throw new Error(ts.flattenDiagnosticMessageText(error.messageText, '\n'));
  const root = dirname(configPath);
  const parsed = ts.parseJsonConfigFileContent(config, ts.sys, root).options;
  const options = {
    ...parsed,
    module: ts.ModuleKind.ESNext,
    moduleResolution: ts.ModuleResolutionKind.Bundler,
    resolveJsonModule: true,
    allowJs: true,
    preserveSymlinks: true,
  };
  return { options, root };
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

/** 해석기가 못 찾는 파일(svg, css 등)도 놓치지 않게 상대 경로와 별칭은 직접 풀어 함께 본다. */
function targets(
  specifier: string,
  from: string,
  options: ts.CompilerOptions,
  root: string,
): string[] {
  const resolved = ts.resolveModuleName(specifier, from, options, ts.sys).resolvedModule;
  const result = resolved ? [resolve(resolved.resolvedFileName)] : [];
  if (specifier.startsWith('.')) result.push(resolve(dirname(from), specifier));
  for (const [pattern, paths] of Object.entries(options.paths ?? {})) {
    const [prefix, suffix] = pattern.split('*');
    if (suffix === undefined) {
      if (specifier === pattern) result.push(...paths.map((path) => resolve(root, path)));
    } else if (specifier.startsWith(prefix) && specifier.endsWith(suffix)) {
      const matched = specifier.slice(prefix.length, specifier.length - suffix.length);
      result.push(
        ...paths.map((path) =>
          resolve(
            root,
            path.replace('*', () => matched),
          ),
        ),
      );
    }
  }
  return result;
}

function toPosix(path: string): string {
  return path.split(sep).join('/');
}

function isInside(dir: string, path: string): boolean {
  const rel = relative(dir, path);
  return rel === '' || (rel !== '..' && !rel.startsWith(`..${sep}`) && !/^[a-z]:/i.test(rel));
}
