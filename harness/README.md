# Bayes 하네스

Claude Code가 Bayes 레포에서 명세대로 일하게 만드는 장치 모음이다.
Gravit 하네스(이슈 기반 흐름, 경로 규칙, 자기보호 훅)의 구조를 따르고, 내용은 Bayes에 맞춰 새로 썼다.
2026-09-30 점검 보고서를 반영한 변경은 `harness/CHANGES.md`에 있다.

## 설치 (Windows)

1. 이 묶음의 **내용물**을 레포 루트(`bayes/`)에 복사한다. `bayes-harness` 폴더째 넣지 않는다
2. 기존 `.gitignore`에 아래 줄이 없으면 추가한다
   ```
   .env
   .claude/settings.local.json
   .claude/logs/
   ```
3. Git for Windows(Git Bash)가 있어야 한다. 훅과 센서는 Git Bash로 돈다
4. `winget install jqlang.jq GitHub.cli`, 그다음 `gh auth login`
   - jq가 없으면 파일, 셸 가드가 모든 호출을 차단한다 (안전 쪽 실패)
5. 이슈 라벨 생성 (Git Bash, `open-issue`가 쓴다)
   ```bash
   for l in "🌼 Feat" "🔨 Fix" "🔥 HotFix" "📚 Docs" "🙆🏻‍♂️ Test" "🚦CICD" "🧹Refactor" "⚡️Chore" "🧪 Analysis"; do gh label create "$l"; done
   ```
6. `develop` 브랜치를 만들고 기본 브랜치로 지정한다
7. **브랜치 보호**를 켠다. 셸 패턴은 모든 푸시 변형을 막지 못한다. main, develop 직접 푸시와 force push는 서버에서 막는다
   ```bash
   RULE='{"required_status_checks":{"strict":true,"contexts":["sensors"]},"enforce_admins":true,"required_pull_request_reviews":null,"restrictions":null,"allow_force_pushes":false,"allow_deletions":false}'
   for b in main develop; do echo "$RULE" | gh api -X PUT "repos/{owner}/{repo}/branches/$b/protection" --input -; done
   ```
   `sensors`는 `harness.yml`의 잡 이름이다. 골격 이후 `ci.yml`의 `build`도 필수 체크에 추가한다
8. Claude Code에 Notion MCP를 연결한다 (`sync-spec`이 기획서를 읽는다). 없으면 Notion에서 내보낸 마크다운으로 대체한다
9. Git Bash에서 `bash .claude/hooks/test-hooks.sh`로 훅이 동작하는지 확인한다
10. 선택: 알림 토스트는 PowerShell에서 `Install-Module BurntToast -Scope CurrentUser`
11. 선택: 개인용 대화 피드백 스킬은 `harness/optional/user-skills/README.md`대로 사용자 범위에 설치한다

### 골격 이슈에서 할 것

- `harness/templates/ArchitectureTest.java`를 app-server의 `src/test`로 옮긴다. 옮기지 않으면 `check-enforcement.sh`가 실패한다
- Java 코드 인텔리전스(LSP) 플러그인을 설치한다. 편집 직후 컴파일 오류가 들어와 Gradle을 돌리기 전에 잡힌다
- CLAUDE.md 빌드 & 실행 절을 채운다

### Windows에서 알아둘 것

- **줄바꿈**: `.gitattributes`가 LF로 고정한다. CRLF가 되면 스크립트가 깨지고 금지어 검사가 무력화된다. 이미 CRLF로 체크아웃된 파일이 있으면 `git add --renormalize .`
- **경로**: Claude Code는 Windows에서 파일 경로를 역슬래시로 넘긴다. 모든 경로 훅은 `_lib.sh`로 정규화한 뒤 비교한다
- **PowerShell 도구**: 설정에서 끈다(`CLAUDE_CODE_USE_POWERSHELL_TOOL=0`, 권한 deny). 켜져 있으면 셸 명령이 PowerShell로 가서 Bash용 가드를 우회한다
- **샌드박스**: Claude Code의 OS 수준 샌드박스는 네이티브 Windows를 지원하지 않는다(WSL2만). 그래서 시크릿 보호는 훅과 권한 deny로 한다. WSL2로 옮기면 `sandbox.filesystem.denyRead`로 바꾸는 것을 검토한다
- **훅이 깨졌을 때**: `pre-file`, `pre-bash`는 `onFailure: "block"`이라 훅이 죽거나 10초를 넘기면 Bash와 Edit가 모두 막힌다. 훅 파일을 고치는 Edit도 막히므로 에이전트가 스스로 복구할 수 없다. 사람이 에디터에서 훅을 고치거나 `git checkout -- .claude/hooks .claude/settings.json`으로 되돌린다
- **훅 비용**: Git Bash는 프로세스 생성이 느리다. 이벤트마다 디스패처 하나만 둔다. 훅을 추가할 때 새 파일을 만들지 말고 디스패처에 검사 함수를 넣는다

## 구성

| 종류 | 위치 | 역할 |
|---|---|---|
| 가이드 | `.claude/CLAUDE.md` | 상호작용 규칙, 절대 규칙 A~F(강제/예정), 크기별 흐름, 참조 지도 |
| 가이드 | `.claude/rules/` (11개) | paths로 자동 로드되는 코딩 규칙 |
| 가이드 | `.claude/spec/` | 요구사항 추적표(SSOT), 열린 질문, 명세 출처, Git, 시크릿 |
| 흐름 | `.claude/skills/` | open-issue → write-plan → write-test(먼저) → 잠금 → implement → write-test(나중) → commit-push → open-pr. 보조: run-test, sync-spec, golden-case, gate-check. 리뷰어 공통 형식: review-format |
| 리뷰어 | `.claude/agents/` | logic(opus, 항상), spec(sonnet, M, L) / compliance(opus), stats(opus), security(sonnet) 해당 변경 시 |
| 가드 | `.claude/hooks/pre-file.sh` | Read, Edit, Write, Grep: 시크릿, 마이그레이션, 하네스 자기보호, 잠긴 테스트 |
| 가드 | `.claude/hooks/pre-bash.sh` | Bash: 위험 명령, 시크릿 출력, 하네스와 잠긴 테스트에 대한 셸 쓰기, 잠금 요청 |
| 피드백 | `.claude/hooks/post-edit.sh` | 편집 직후 문구 검사(실패만 보고), 이번 턴 편집 표시 |
| 피드백 | `.claude/hooks/stop-verify.sh` | 이번 턴에 편집이 있을 때만 verify-fast |
| 인계 | `.claude/hooks/session-start.sh` | 브랜치, 크기, 진행 줄, 잠금 상태, 남은 결정 |
| 센서 | `harness/scripts/` | 금지어와 면책(Java 리터럴 포함), 모듈 경계, 요구사항 추적, 문서-코드 정합, 테스트 잠금, 강제 수단 |
| 도구 | `harness/scripts/lock-tests.sh` | 먼저 테스트 잠금과 해제 (사용자 확인 필요) |
| 측정 | `harness/scripts/harness-stats.sh`, `log-review.sh` | 훅 결정과 리뷰 판정 집계 |
| 센서 | `harness/templates/ArchitectureTest.java` | 모듈 의존, 인자 없는 `now()` 금지 (골격 이슈에서 설치) |
| CI | `.github/workflows/` | harness.yml(센서, 훅 테스트), ci.yml(빌드, 통합 테스트), sync-notion.yml(추적표, 열린 질문 → Notion, 머지된 PR → 진행사항 DB) |
| 도구 | `harness/scripts/sync-notion.py` | 마크다운을 Notion 블록으로 바꿔 두 자동 생성 페이지를 다시 쓴다. `log-pr`은 머지된 PR을 진행사항 DB에 한 행으로 남긴다. `--dry-run`은 Notion을 호출하지 않는다 |

## 지금 비어 있는 것

- **추적표 내용**: 기획 검토 후 `sync-spec`으로 채운다. 그 전까지 이슈에 REQ를 붙일 수 없다
- **빌드 명령**: 골격 이슈에서 CLAUDE.md에 채운다
- **모듈 경계**: `boundaries.conf`와 ArchUnit 모듈 목록은 명세 초안 기준이다. ARCH 영역이 채워지면 맞춘다

## 추가 예정

| 항목 | 시점 |
|---|---|
| `release.yml` | 배포 준비 주차 |
| 커버리지 기준 (JaCoCo) | 골격 이후 |
| 뮤테이션 테스트 (PIT, stats와 classifier 모듈) | 통계, 분류 로직이 생긴 뒤. AI가 쓴 테스트의 품질을 숫자로 본다 |
| `weekly-ops` 스킬 | 공개 베타 즈음 |
| `optimize-performance` 스킬, performance-reviewer | 발송 부하 테스트 주차 (측정 기준이 생긴 뒤) |
| `review-feedback` 스킬 | 코드래빗을 붙이게 되면 |

## 키워 나가는 규칙과 걷어내는 규칙

모든 장치는 "모델이 이걸 못 한다"는 가정이다. 실패를 본 뒤에 넣고, 쓸모가 없어지면 뺀다.

넣을 때: 에이전트가 같은 실수를 두 번 하면 말로 다시 지시하지 말고 장치를 하나 추가한다.

- 문구 실수 → `forbidden-words.txt` (허용 복합어는 `!`)
- 구조 실수 → `boundaries.conf` 또는 ArchUnit 규칙
- 명세 누락 → 추적표 행 + 테스트 태그
- 판단 실수 → 해당 경로의 `.claude/rules/*.md`에 한 줄
- 리뷰어가 같은 지적을 반복 → 센서로 승격하고 리뷰어의 "볼 것"에서 뺀다
- 훅을 고치면 `test-hooks.sh`에 케이스를 추가한다
- 센서 스크립트를 추가하면 `settings.json` allow에 정확한 파일 이름으로 넣는다(와일드카드 금지). 확인 없이 실행되는 스크립트는 자기보호 대상이어야 하며, `test-hooks.sh`가 둘의 일치를 검사한다
- "예정" 장치가 생기면 `check-enforcement.sh`에 한 줄, CLAUDE.md 표기를 `강제`로

뺄 때: 한 달에 한 번 `harness/scripts/harness-stats.sh {YYYY-MM}`를 본다.

- 석 달 동안 한 번도 발동하지 않은 검사 → 제거 후보. 사고가 나면 되돌리기 어려운 것(시크릿, 마이그레이션)은 남긴다
- 리뷰어가 석 달 동안 `통과`만 냈다 → 모델을 한 단계 낮추거나 다른 리뷰어에 합친다
- 모델을 바꾼 뒤에는 크기 S/M 기준, 계획서 상세도, 리뷰어 구성을 다시 본다
- 같은 날 Claude Code에서 `/doctor prompt-audit`를 돌려 CLAUDE.md와 `rules/`의 낡거나 서로 충돌하는 지침을 찾는다. 지적된 줄은 근거가 된 실패가 아직 유효한지 보고 지우거나 고친다
- 훅이나 센서가 느려졌는지 본다. 기준: 훅 1회 1초 미만, `verify-fast.sh` 10초 미만 (Windows Git Bash). 넘으면 줄마다 프로세스를 띄우는 코드부터 찾는다

## 외부 도구 도입 기준

Graphify, ECC, Headroom, Ponytail 같은 외부 하네스 도구는 아래를 모두 만족할 때만 시험한다.

1. `harness-stats.sh`나 실제 세션에서 그 도구가 푸는 문제가 **관측됐다** (탐색 토큰, 과잉 구현, 출력 크기 등)
2. 기존 장치와 역할이 겹치지 않는다. 겹치면 어느 쪽을 따를지 에이전트가 헷갈린다
3. 레포가 아니라 **사용자 범위**에 설치하고 버전을 고정한다. 효과가 없으면 레포를 건드리지 않고 뺀다
4. 절대 규칙 C(숫자는 LLM이 만들지 않는다)를 흐리지 않는다. 공시, 주가, 통계 원본을 요약하거나 압축해 보여주는 도구는 golden-case와 fixture 작업에서 끈다

| 도구 | 시험할 신호 |
|---|---|
| Graphify | Java 파일이 수백 개를 넘고 LSP로도 탐색 비용이 크다 |
| ECC | 설치하지 않는다. AgentShield 보안 스캔을 가끔 한 번 돌리고, Spring Boot 스킬은 읽고 필요한 한 줄만 rules로 옮긴다 |
| Headroom | 토큰 한도가 실제 병목이다. 먼저 Gradle 출력 줄이기(`--quiet`, 실패만 보고)로 해결되는지 본다 |
| Ponytail | 과잉 구현이 반복된다. 먼저 logic-reviewer의 "요구사항에 없는 추상화" 지적으로 충분한지 본다 |
