# [PLAN-62] 프론트 추가 전 백엔드를 backend/로 이동

> 이슈: #62 / 브랜치: chore/62-backend-dir
> 요구사항: REQ-ARCH-21, REQ-ARCH-02, REQ-TEST-09

## 목표
루트에 펼쳐진 Spring 프로젝트를 `backend/`로 옮겨 최상위를 `backend/`, `frontend/`(다음 단계), `research/`, `docs/`로 나눈다.
코드, 패키지, 빌드 구성(단일 Gradle 프로젝트)은 바꾸지 않고 위치와 그 위치를 가리키는 경로만 바꾼다.

## 영향 범위
- 이동(`git mv`): `src/`, `build.gradle`, `settings.gradle`, `gradlew`, `gradlew.bat`, `gradle/`(wrapper, `libs.versions.toml`), `.env.example` → `backend/` (D1 (A) 기준)
- 수정, 하네스 (경로 참조 65곳):
  - `.claude/CLAUDE.md` - 빌드 명령, 리뷰어 기준(`src/main` → `backend/src/main`), 경로 기준 한 줄(D2)
  - `.claude/rules/*.md` - `paths:`가 `src/main/…`으로 시작하는 batch, client, compliance, domain, module, persistence, stats, web. `**/src/…`로 시작하는 글롭(common, test, compliance 일부)은 그대로 맞는다. 도구가 읽는 구체 파일 경로(compliance.md의 금지어 목록 등)도 고친다
  - `.claude/scripts/check-compliance.sh` - 금지어 목록 경로, 검사 대상 정규식, 면책 문구 복사 검사 범위
  - `.claude/hooks/test-hooks.sh` - 사례 경로를 `backend/…`로. 훅 본체의 패턴(`db/migration`, `compliance/forbidden-words.txt`)은 앵커가 없어 그대로 맞는다
  - `.claude/settings.json` - `./gradlew` 허용 규칙을 새 명령 형태에 맞춘다
  - `.claude/skills/commit-push`, `run-test`, `open-pr`, `write-plan/template` - 명령과 경로
  - `.claude/spec/secret-convention.md` - `.env.example` 위치
  - 위 중 `.claude/scripts`, `.claude/hooks`, `.claude/settings.json`은 훅이 보호하는 파일이라 수정할 때 사용자 승인 요청이 뜬다
- 수정, 그 밖:
  - `.github/workflows/ci.yml` - 작업 디렉터리 `backend`
  - `.gitignore` - `!gradle/wrapper/gradle-wrapper.jar`는 루트 기준이라 `!backend/gradle/wrapper/gradle-wrapper.jar`로. 안 고치면 다음 wrapper 업그레이드 때 jar가 `*.jar`에 걸려 커밋에서 빠진다
  - `src/main/resources/application.yml` - 주석 "레포 루트의 .env.example"을 `backend/.env.example`로
  - `README.md` - 구조 소개를 새 위치에 맞춘다
- 변경 없음:
  - Java 코드와 패키지, `build.gradle` 내용
  - 마이그레이션 파일 내용. 위치만 옮긴다. Flyway는 클래스패스 `db/migration`과 버전, 체크섬으로 찾으므로 영향이 없다
  - `research/` (REQ-ARCH-02)
  - `docs/adr/`, 과거 계획서, `open-questions.md`의 옛 경로. 당시 기록이라 그대로 둔다
  - `requirements.md` (D2)

## 구현 계획
> 메인 코드 변경이 없어 의존 방향 대신 작업 순서로 적는다.

1. **이동** (REQ-ARCH-21): `git mv`만 담은 커밋을 따로 만든다. 내용 변경을 섞지 않아 rename 판정과 파일별 이력(`git log --follow`)이 유지된다
2. **빌드 경로** (REQ-TEST-09): ci.yml, .gitignore, application.yml 주석
3. **하네스**: 위 목록. 백엔드 명령은 `cd backend && ./gradlew …` 형태로 통일한다 (D1 (A))
4. **문서**: CLAUDE.md 빌드 명령과 경로 기준(D2), README
5. **진행 중 브랜치**: `analysis/56-gate1-judgement`가 새로 만든 `src/integrationTest/…/TypeStatLookupLatencyIntegrationTest.java`는 그 브랜치에 develop을 합칠 때 `backend/` 아래로 옮긴다 (머지 뒤 지원)

## 결정 필요
- [x] D1 Gradle 파일 위치 - (A) Gradle 파일까지 전부 `backend/` / (B) 루트에 `settings.gradle`, `gradlew`, `gradle/`을 두고 `backend`를 하위 프로젝트로 include. 추천 (A)
  - (A): 루트에는 `backend/`, `frontend/`, `research/`, `docs/`, README만 남는다. 백엔드와 프론트가 각자 도구(`backend/gradlew`, `frontend/package.json`)를 가진다. 명령이 `cd backend && ./gradlew test`로 바뀌어 권한 규칙과 스킬 명령을 고쳐야 하고, 하위 디렉터리로 `cd`하는 명령에서 권한 확인이 한 번 더 뜰 수 있다
  - (B): 루트에서 `./gradlew test`가 그대로 돌아 하네스 명령 변경이 적다. 대신 루트에 Gradle 파일 4개가 남고, 빈 루트 프로젝트와 하위 프로젝트 하나로 구성되어 ADR-0007(단일 Gradle 프로젝트)의 "단일"이 문서상 애매해진다
  - **결정: (A) (2026-12-13)**
- [x] D2 추적표와 규칙 본문의 `src/…` 경로 - (A) 그대로 두고 CLAUDE.md에 "백엔드 경로(`src/…`)는 `backend/` 기준" 한 줄 / (B) requirements.md와 규칙 본문의 경로를 모두 `backend/src/…`로. 추천 (A)
  - (A): 명세 원본(Notion)과 추적표 문구가 그대로라 Notion 동기화 대상이 아니다. 도구가 실제로 읽는 경로(규칙 적용 경로, 스크립트, 훅 사례, CI)는 모두 고친다
  - (B): 문서만 읽어도 위치가 정확하다. 대신 추적표 12행이 바뀌어 Notion 동기화가 돌고, 명세 원본과 어긋난다
  - **결정: (A) (2026-12-13)**

## 검증

> 먼저 테스트 확인: 해당 없음 (새 로직이 없다. 기존 테스트가 새 위치에서 그대로 통과하는지로 확인한다)

| REQ | 계층 | 순서 | 확인 | 시나리오 |
|---|---|---|---|---|
| REQ-ARCH-21 | 빌드 | 나중 | `cd backend && ./gradlew build -x integrationTest` | 단위, 계약, 아키텍처 테스트가 이동 전과 같은 632개로 통과하고 spotlessCheck 통과 |
| REQ-TEST-09 | 통합 | 나중 | `cd backend && ./gradlew integrationTest` | 이동 전과 같은 248개 통과 |
| - | 하네스 | 나중 | `bash .claude/hooks/test-hooks.sh` | backend 경로 사례로 마이그레이션, 금지어 목록 보호가 그대로 동작 |
| - | 하네스 | 나중 | `bash .claude/scripts/check-compliance.sh` | 통과. 금지어를 넣은 임시 파일을 `backend/src/main/resources/templates/`에 두면 실패하는지도 확인하고 지운다. 경로를 잘못 고치면 아무것도 검사하지 않고 통과하기 때문 |
| - | 하네스 | 나중 | 규칙 적용 경로 대조 | `.claude/rules/*.md`의 각 `paths:` 글롭이 이동 전과 같은 파일 수를 잡는다 (아직 없는 모듈 경로는 둘 다 0개) |
| - | CI | 나중 | PR의 ci, harness 워크플로 | 둘 다 통과 |
| REQ-ARCH-02 | 수동 | 나중 | `research/` | Gradle 빌드 밖, 변경 없음 |

## Deviation Log
- README에 구조 소개가 없어 고칠 경로가 없었다. 대신 최상위 구조와 백엔드 명령을 짧게 추가했다
- `test-hooks.sh`: 기존 `./gradlew test` 사례는 두고 `cd backend && ./gradlew test` 사례를 더했다
- `settings.json`: 복합 명령을 하위 명령별로 판정하지 않는 경우에 대비해 허용(`cd backend && ./gradlew *`)과 거부(`cd backend && ./gradlew *flywayClean*`)를 둘 다 더했다. 기존 규칙은 그대로 둔다
- logic 리뷰 반영: 메인 세션의 Bash는 `cd`한 디렉터리를 다음 명령까지 유지해서, `cd backend && ./gradlew …` 뒤의 루트 기준 명령(`bash .claude/scripts/…`, `git add`)이 `backend/`에서 실행된다. `settings.json`에 `CLAUDE_BASH_MAINTAIN_PROJECT_WORKING_DIR=1`을 더해 명령마다 레포 루트로 돌아오게 했다
- 확인 결과: 단위, 계약, 아키텍처 632개와 spotlessCheck, 통합 248개 통과(이동 전과 같은 수). 규칙 적용 경로 글롭 22개 모두 이동 전과 같은 파일 수. 문구 검사는 통과했고, `backend/src/main/resources/templates/`의 금지어 임시 파일로 실제로 실패하는 것을 확인한 뒤 지웠다
