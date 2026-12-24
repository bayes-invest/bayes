# [PLAN-66] 프론트엔드 뼈대(Next.js)와 개발 환경 구성

> 이슈: #66 / 브랜치: feat/66-frontend-skeleton
> 요구사항: REQ-WEB-29, REQ-WEB-32, REQ-WEB-25, REQ-DIS-15, REQ-DIS-16, REQ-CI-01, REQ-CI-02

## 목표
`frontend/`에 화면 기능 없는 Next.js 뼈대를 만들고, 화면을 얹기 전에 린트, 테스트, 목업 차단, CI, 하네스를 갖춘다 (ADR-0009).
Vercel 연결, API 호출, 면책 푸터(REQ-DIS-06, API 값 필요)는 넣지 않는다.

## 버전 기준 (2026-12-23 npm 확인)
- Next.js 16.5, React 19.3, Tailwind 4.3, Vitest 5.1, Prettier 3.10. 패키지 관리자는 npm(`package-lock.json`), CI는 Node 24
- **TypeScript 6.0.x**: 최신은 7.1이지만 `eslint-config-next` 16.5의 peer가 `<6.1.0`이다
- **ESLint 9.39.x**: 최신은 10이지만 `eslint-config-next`가 쓰는 `eslint-plugin-react` 7.37의 peer가 `^9.7`까지다. `react/no-danger`가 이 플러그인의 규칙이라 뺄 수 없다

## 영향 범위
- 신규, 프론트:
  - `frontend/package.json`, `package-lock.json`, `tsconfig.json`, `next.config.ts`, `eslint.config.mjs`, `postcss.config.mjs`, `vitest.config.mts`, Prettier 설정, `.env.example`
  - `frontend/config/backend-url.ts` - 백엔드 주소 결정과 rewrites
  - `frontend/config/mock-guard.ts` - 목업 import 검사
  - `frontend/src/app/layout.tsx`, `page.tsx`, `globals.css`
- 신규, 도구: `.mcp.json`, `.claude/skills/` 아래 외부 스킬 (D2), `.claude/agents/frontend-reviewer.md` (D4)
- 수정:
  - `.github/workflows/ci.yml` - 프론트 작업 (D1)
  - `.gitignore` - `node_modules/`, `.next/`, `next-env.d.ts`, `*.tsbuildinfo`
  - `.claude/rules/frontend.md` - 폴더 구조, 린트, 테스트, 목업 규칙. `.claude/rules/test.md` - 프론트 테스트는 frontend.md를 보라는 한 줄
  - `.claude/skills/commit-push`, `run-test`, `write-test`, `open-pr` - 프론트 명령과 리뷰어 (D4)
  - `.claude/CLAUDE.md` - 리뷰 기준(D4), 프론트 명령
  - `.claude/settings.json` - 프론트 명령 허용, typescript-lsp 활성화 (훅이 승인을 요청한다)
  - `.claude/spec/requirements.md` - REQ-WEB-35, REQ-CI-08 신설, REQ-CI-02 문구 변경 (D1)
  - `README.md` - 구조와 명령

## 구현 계획

1. **프로젝트 생성** (REQ-WEB-29): 위 버전으로 구성한다. 화면 코드는 `frontend/src`, 빌드 도구 코드는 `frontend/config`(`build/`는 `.gitignore`에 걸린다)
2. **같은 출처 API** (REQ-WEB-25): `/api/:path*`를 `{BACKEND_URL}/api/:path*`로 넘긴다. 다른 경로(`/actuator` 등)는 넘기지 않는다
   - `resolveBackendUrl(env: Record<string, string | undefined>, phase: string): string` - 개발에서는 기본값 `http://localhost:8080`. 운영 빌드에서 `BACKEND_URL`이 없거나 http(s) 주소가 아니면 예외. rewrites 주소는 빌드 때 고정되어, 빠뜨리면 배포본이 localhost를 부른다
   - `apiRewrites(backendUrl: string): { source: string; destination: string }[]`
3. **목업 차단** (REQ-WEB-35, 절대 규칙 C): 목업은 `frontend/src/mocks/`에만 둔다. 화면 코드는 목업을 import하지 않는다. 로컬 개발용 목업은 별도 API 서버로 띄워 `BACKEND_URL`로 연결한다(목업이 처음 필요한 이슈에서 만든다)
   - `findMockImports(srcDir: string): { file: string; specifier: string }[]` - 목업과 테스트를 뺀 파일에서 목업을 가리키는 정적 import, 재수출, `import()`, `require`를 찾는다. 별칭(`@/mocks`)과 상대 경로를 모두 TypeScript 해석기로 푼다
   - `next.config.ts`가 운영 빌드 단계에서 불러 하나라도 있으면 빌드를 실패시킨다. npm 스크립트에 걸면 `next build`를 직접 부를 때 빠져나간다
   - 한계: 경로가 변수인 `import(x)`는 잡지 못한다. frontend.md에서 금지한다
4. **검사 도구** (REQ-WEB-32): ESLint(`next/core-web-vitals`, `next/typescript`, `react/no-danger: error`), Prettier, Vitest + React Testing Library
5. **레이아웃과 빈 페이지**: `lang="ko"`, 문구는 D3
6. **CI** (REQ-CI-02, REQ-CI-08): D1
7. **개발 도구**: D2. MCP는 버전을 고정하고 chrome-devtools-mcp는 사용 통계 전송을 끈다
8. **하네스와 문서**: 위 수정 목록

## 결정 필요
- [x] D1 CI 구성 - (A) 경로 필터 없이 모든 PR에서 백엔드와 프론트 작업을 나란히 돌린다 / (B) 바뀐 쪽만 돌린다. 추천 (A)
  - (A): 백엔드 작업이 약 1분 30초~2분 40초이고 공개 레포라 실행 비용이 없다. REQ-CI-02를 그대로 두고 프론트 작업을 REQ-CI-08로 신설한다
  - (B): 프론트만 고친 PR이 1~2분 빨라진다. 필터가 틀리면 검사가 조용히 빠지고 REQ-CI-02 문구를 바꿔야 한다
  - **결정: (B) (2026-12-23)**. 검사가 빠지는 위험은 이렇게 줄인다: develop 푸시는 늘 둘 다 돌리고, `ci.yml`이 바뀌면 둘 다 돌린다. 바뀐 파일은 외부 액션 없이 `git diff`로 구한다
- [x] D2 개발 도구 설치 - (A) 레포에 공유하되 impeccable은 훅 없이 / (B) 전부 플러그인으로, impeccable 훅 포함 / (C) 전부 사용자 전역. 추천 (A)
  - 공통: Vercel 스킬 3개(MIT)는 `.claude/skills/`에 복사, MCP 2개는 `.mcp.json`, typescript-lsp는 공식 플러그인 + 전역 `typescript-language-server`
  - (A): impeccable은 스킬만 사용자 전역에 두고 원격 측정을 끈다. 글꼴 색인 등 1MB가 넘는 파일을 공개 레포에 넣지 않는다
  - (B): 편집마다 디자인 검사가 자동으로 돈다. 대신 훅 3개가 모델 승인 없이 실행되고 첫 실행에서 엔진 바이너리를 내려받을 수 있다
  - **결정: (A) (2026-12-23)**
- [x] D3 빈 페이지 문구 - (A) 제목과 본문 모두 서비스 이름 "Bayes"만 / (B) README 소개 문장도 함께. 추천 (A). 추적표에 소개 문구가 없다
  - **결정: (A) (2026-12-23)**
- [x] D4 프론트 코드 리뷰어 - (A) logic-reviewer 범위를 `frontend/`로 넓힌다 / (B) frontend-reviewer를 새로 만든다. 추천 (A). 볼 것이 REQ 대비 동작(갱신 주기, 재검증, 404)이라 logic의 역할과 같다. 화면 문구는 지금처럼 compliance가 본다
  - **결정: (B) (2026-12-23)**

## 검증

> 먼저 테스트 확인: 완료 (2026-12-23)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-25 | 단위 | 먼저 | `frontend/config/backend-url.test.ts` | `/api/*`만 백엔드로 넘긴다. 개발은 기본 주소, 운영 빌드는 주소가 없거나 형식이 틀리면 실패. 끝 슬래시 정리 |
| REQ-WEB-35 | 단위 | 먼저 | `frontend/config/mock-guard.test.ts` | 별칭, 상대 경로, 재수출, `import()`, `require`, JSON을 잡는다. 테스트 파일과 목업끼리의 import, 이름만 비슷한 폴더(`mocks-guide`)는 잡지 않는다 |
| REQ-WEB-32 | 단위 | 먼저 | `frontend/config/eslint-rules.test.ts` | `dangerouslySetInnerHTML`이 있으면 `react/no-danger` 오류, 텍스트 바인딩은 통과 |
| REQ-WEB-29 | 단위 | 나중 | `frontend/src/app/page.test.tsx` | 빈 페이지가 렌더링된다 (RTL 동작 확인) |
| REQ-WEB-35 | 수동 | 나중 | `npm run build` | 임시로 목업을 import하면 실제 빌드가 실패하고, 지우면 통과 |
| REQ-WEB-25 | 수동 | 나중 | 로컬 실행 | 가짜 백엔드를 띄우고 `/api/x`가 전달되는지 확인 |
| REQ-DIS-15, REQ-DIS-16 | 센서 | 나중 | `check-compliance.sh` | 통과. `frontend/src`에 금지어 임시 파일을 두면 실패 |
| REQ-CI-01, REQ-CI-02, REQ-CI-08 | 수동 | 나중 | PR의 ci, harness 워크플로 | 모두 통과 |

## Deviation Log
- 뼈대: `frontend/config/backend-url.ts`, `frontend/config/mock-guard.ts`
- 뼈대: `frontend/eslint.config.mjs` - `react/no-danger`가 빠져 있다. 구현에서 더한다
- ESLint 9.39.5는 npm에서 지원 종료로 표시된다. `eslint-plugin-react`가 ESLint 10을 지원하면 올린다
- `frontend/next.config.ts`: `next typegen`도 운영 빌드 단계로 설정을 읽어 `BACKEND_URL` 없이는 실패한다. 타입 검사는 `tsc --noEmit`만 쓰고, 라우트 타입은 `npm run build`가 검사한다
- `findMockImports`는 `tsconfig.json`의 별칭을 읽어 해석한다. 별칭이 늘어도 검사가 따라간다
- 외부 스킬 출처와 우선순위를 `.claude/skills/THIRD_PARTY.md`에, impeccable 원격 측정 끄기를 `.impeccable/config.json`에 두었다
- 확인 결과: 단위 31개 통과. 실제 빌드에서 목업 import와 `BACKEND_URL` 누락이 각각 실패했고, 가짜 백엔드로 `/api/*` 전달과 `/actuator/health` 404를 확인했다. `frontend/src`의 금지어 임시 파일로 문구 센서가 실패하는 것도 확인하고 지웠다. MCP 두 개는 도구 목록까지 응답했다
- 리뷰 반영(2026-12-23, 사용자 승인): 화면 코드가 테스트 파일이나 `src` 밖 파일을 거쳐 목업을 불러오는 경로, 별칭으로 부른 svg와 css를 막고 `mock-guard.test.ts`에 케이스 7개를 더했다(확인받은 기존 케이스는 그대로). CI 필터는 `core.quotepath=false`로 한글 파일명을 놓치지 않게 했다
