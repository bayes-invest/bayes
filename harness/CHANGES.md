# 하네스 변경 기록

## 2026-11-05 경량화와 고장 수정 (#8)

근거: Windows Git Bash 실측과 `.claude/logs/harness.tsv` 기록. 구조(흐름, 리뷰어, 테스트 잠금, 규칙 수)는 바꾸지 않았다. 첫 M 작업 이후 통계로 다시 본다.

| 대상 | 이전 | 이후 |
|---|---|---|
| `check-spec-trace.sh`, `check-doc-code.sh` | 추적표 한 줄마다 `echo \| xargs` (119초, 98초) | awk 한 번으로 파싱 |
| `verify-fast.sh` 전체 | 4분 11초. Stop 훅 제한(120초)을 넘겨 턴 종료 검사가 결과를 내지 못했다 | 2.2초 |
| `pre-bash.sh` | 모든 명령에 검사 20여 개 (약 0.9초) | 한 줄짜리 `git status/log/diff/show/branch/rev-parse`, `ls`, `pwd`는 바로 통과 (0.16초). 연결, 리다이렉트, 치환, 줄바꿈, 파일 쓰기나 외부 실행 옵션(`--output`, `--no-index`, `--ext-diff`, `--upload-pack`의 앞부분), `.env`가 있으면 전체 검사. `git fetch`는 `--upload-pack`이 셸 명령을 실행하므로 제외 |
| 마이그레이션 셸 검사 | 명령 어딘가에 `db/migration`과 `>`가 있으면 확인 요청 | 쓰기 연산 바로 뒤에 마이그레이션 경로가 올 때, 또는 `cd`로 마이그레이션 폴더에 들어간 뒤 쓰기 연산이 있을 때(`2>/dev/null`, `2>&1` 제외, 역슬래시 경로 포함) |
| 하네스 자기보호 | `harness/scripts/` 전체 | 센서(`check-*`, `verify-fast`), `lock-tests`, 확인 없이 실행되는 `log-review`, `harness-stats`. `sync-notion.py`는 제외 (하루 11번 확인 요청이 모두 이 파일) |
| 스크립트 실행 허용 (settings allow) | `harness/scripts/*` 와일드카드 | 실제 파일 이름만 하나씩 (`verify-fast`, 센서 6개, `harness-stats`, `log-review`). 원칙: 확인 없이 실행되는 스크립트는 반드시 자기보호 대상이다. `check-*` 같은 와일드카드는 보호 정규식 밖의 새 파일(`check-x1.sh`, `check-evil.py`)을 만들어 확인 없이 실행하는 우회를 남긴다. `test-hooks.sh`가 allow 항목 형식과 보호 여부를 검사한다 |
| git 위험 옵션 | 어디서도 검사하지 않음 (allow의 `git diff*`, `git fetch*`가 확인 없이 실행) | `--output`, `--upload-pack`, `--ext-diff`, `--no-index`(앞부분 축약 포함)가 있으면 확인 |
| `pre-file`, `pre-bash` 훅 설정 | 훅이 죽거나 시간을 넘기면 통과 | `onFailure: "block"`, 제한 10초. 출처: Claude Code hooks 문서 "Block the action when a hook fails" (v2.1.295 이상, 설치 2.1.318). 깨졌을 때 복구 방법은 README |
| `log-review.sh` | 아무 값이나 기록 (`logic`과 `logic-reviewer`, `수정필요`와 `수정 필요`가 섞임) | 에이전트 이름과 review-format 판정만 받음 |
| `run-test` 스킬 | 메인 대화에서 실행 | `context: fork`로 실행하고 보고만 받음 (출처: Claude Code skills 문서 frontmatter. `background: false`는 요약으로만 확인해, 첫 사용 때 결과를 기다리는지 본다) |
| `check-doc-code.sh` (기존 버그) | 검사할 파일이 하나뿐이면 `grep`이 파일명을 빼고 출력 | `grep -H`로 항상 파일명 표시 |
| 월간 점검 (README) | `harness-stats.sh` | `/doctor prompt-audit`와 훅, 센서 속도 기준 추가 |

- `test-hooks.sh`에 빠른 통과와 우회 시도, 오탐, 보호 범위, 센서 파싱(공백, CRLF, 폐기), 리뷰 기록 검증 케이스를 추가했다. PR 리뷰(logic, security)에서 나온 회귀(`git fetch --upload-pack`, `cd` 후 마이그레이션 쓰기)도 케이스로 남겼다

### 하지 않은 것

- **Stop 훅의 `asyncRewake`**: 공식 문서가 Stop 이벤트에서의 동작을 설명하지 않고, `asyncRewake`에도 timeout은 그대로 적용된다. 센서가 2초로 줄어 동기 실행으로 충분하다
- **자기보호에서 센서 제외**: 이슈 초안은 `harness/scripts/` 전체 보호 해제였다. 센서를 약하게 고치면 CI도 같은 스크립트를 쓰므로 함께 약해진다. 확인 요청 11건은 모두 `sync-notion.py`였으므로 그 파일만 뺐다
- **`sync-notion.py` 재보호**: security 리뷰가 CI에서 Notion 토큰을 다룬다는 이유로 제안했다. 다시 보호하면 이번 변경의 효과가 없어진다. 이 파일은 확인 없이 실행되지 않고, 토큰을 유출하는 변경은 PR diff와 security 리뷰에서 드러나므로 보호하지 않는다
- **빠른 통과의 `git branch -D/-m/-f`**: 이전 전체 검사도 잡지 않던 명령이라 이번 범위에서 다루지 않았다

### 알려진 한계

셸 명령 문자열을 패턴으로 검사하는 방식은 모든 변형을 막지 못한다 (`pre-bash.sh` 첫 주석). 리뷰에서 나온 것 중 이번에 막지 않은 것을 남긴다. 사고가 실제로 나면 장치를 추가한다.

- `WRITE_OPS` 밖의 쓰기 수단(`python -c`, `printf | dd` 등)으로 하네스나 마이그레이션 파일을 쓰는 경우
- 이전 호출에서 `cd`한 위치에서 상대 경로로 마이그레이션을 쓰는 경우, `cd` 뒤 다른 폴더로 나가서 쓰는 명령의 오탐
- 커밋 메시지 등 문자열 안에 `--output` 같은 git 옵션 이름이 들어가면 확인 요청이 뜬다 (오탐)
- 글로브, 따옴표로 쪼갠 `.env` 경로를 git이나 셸 명령으로 읽는 경우. 시크릿 보호는 settings deny와 `pre-file.sh`가 맡는다

## 2026-09-30 점검 반영

근거: `bayes-harness-review.md` (Bayes 프로젝트 문서 `claude/harness-review-2026-09-30.md`). 괄호 안은 보고서 항목 ID.

### 흐름

- **작업 크기 S/M/L 도입** (H1). `open-issue`가 제안하고 사용자가 확정한다. S는 계획서와 먼저 테스트 없이 logic 리뷰만
- **`write-test`(나중)가 전체 실행을 맡는다**. 기본 흐름에서 `run-test`를 뺐다 (같은 테스트를 두 번 돌리던 단계). `run-test`는 보조 스킬로 남는다
- **계획서 상세도를 크기에 맞춘다** (H1). M은 먼저 테스트가 부르는 공개 API만 시그니처까지
- **먼저 테스트 잠금은 사람이 건다** (G1). `write-test`(먼저)는 뼈대를 만들어 빨간불을 확인하고 사용자에게 보인 뒤 멈춘다. 잠금은 `harness/scripts/lock-tests.sh`, 에이전트가 부르면 훅이 확인을 요청한다
- **계획서 `크기`, `진행` 줄** (G5). 스킬이 끝날 때마다 진행 줄을 갱신하고, 세션 시작 훅이 읽는다. 단계 사이에는 `/clear`
- **스킬 모델 지정 정리** (B2). 사용자와 대화가 이어지는 스킬(open-issue, write-plan, sync-spec, golden-case, gate-check, commit-push)에서 `model`, `effort`를 뺐다. 사용자가 답하면 풀리는 설정이라 오해만 준다. CLAUDE.md에 세션 모델 운용 한 줄
- **commit-push 후반 명령을 settings allow로** (B2). `git add`, `git commit -m`, `git push`, `git push -u origin HEAD`

### 훅 (H3, H4, B1, B3, G4, G5, G6)

| 이전 | 이후 |
|---|---|
| `guard-secrets.sh`, `protect-migrations.sh`, `protect-claude-config.sh`, `protect-test-first.sh` (편집 1회에 4개) | `pre-file.sh` 하나 (Read, Edit, Write, **Grep**) |
| `block-dangerous-commands.sh` + `guard-secrets.sh`의 Bash 부분 | `pre-bash.sh` 하나 |
| 없음 | `post-edit.sh`: 사용자 노출 파일 편집 직후 그 파일만 금지어 검사, 실패만 보고 |
| `stop-verify.sh`: 작업 트리에 변경이 있으면 매 턴 | 이번 턴에 편집이 있을 때만, 실패한 줄만 보고 |
| 없음 | `session-start.sh`: 브랜치, 크기, 진행 줄, 잠금 상태, 남은 결정 |

- 테스트 잠금 보호가 계획서 표가 아니라 잠금 파일(`PLAN-{번호}.lock`, 경로와 git blob 해시)을 본다. 표에서 `먼저`를 `나중`으로 바꾸거나 경로를 바꿔도 보호가 풀리지 않는다 (B1)
- 잠긴 테스트에 대한 셸 쓰기(`sed -i`, `>`, `git checkout --`, `git mv` 등)도 확인을 요청한다 (B1)
- 시크릿 가드가 Grep의 `path`, `glob`을 본다. `.env.dev`, `.env.production`, `id_ed25519`, `.p12`까지 넓히고 settings deny와 맞췄다 (B3)
- Bash에서 `python`, `node`, `jq` 등으로 `.env`를 읽는 경로를 추가로 막는다
- `HEAD:main` 푸시, 뒤에 붙은 `--force`를 확인 요청으로. 최종 방어선은 서버 브랜치 보호 (B4, README 설치 7단계)
- 모든 ask/deny/block을 `.claude/logs/harness.tsv`에 기록한다 (G6). 자가 테스트는 임시 파일에 기록한다
- 모든 가드가 jq 없으면 차단한다. 이전에는 `protect-test-first.sh`만 통과였다 (B5)
- 신규 마이그레이션 파일은 origin/main을 확인할 수 없어도 Edit를 허용한다 (없는 파일이라 덮어쓸 것이 없다)
- 20회 편집 기준 pre-file 디스패처 약 0.8초 (Linux). Windows Git Bash에서는 이전 대비 프로세스 수가 1/4 수준

### 센서

- `check-compliance.sh`: `module-notifier`, `module-summary`의 **Java 문자열 리터럴과 텍스트 블록**도 검사한다 (G3). `Disclaimer.java`는 제외하고 compliance-reviewer가 본다. 검사 순서는 OQ-10
- `check-test-lock.sh` (신규): 잠긴 테스트의 해시를 대조한다. 훅이 놓친 경로를 사후에 잡는다 (B1)
- `check-enforcement.sh` (신규): 골격 이후 ArchitectureTest가 없으면 실패한다 (G2)
- `check-spec-trace.sh`: 테스트 태그를 한 번만 모아 조회한다 (B5)
- `lock-tests.sh`, `log-review.sh`, `harness-stats.sh` (신규)
- `verify-fast.sh`에 test-lock, enforcement 추가

### 가이드

- CLAUDE.md 절대 규칙의 강제 수단을 `강제`와 `예정`으로 나눴다 (G2). 참조 지도를 줄였다 (B5)
- `common.md`, `domain.md`의 "ArchUnit이 막는다"를 "골격 이후"로 (G2)
- `test.md`: 뼈대, 빨간불, 사용자 잠금 절차
- `compliance.md`: 면책은 검사 후에 붙인다, 편집 직후 검사
- `open-questions.md`: OQ-10 면책 문구와 금지어 검사 순서 (G3)
- 이슈 템플릿(feat, fix, refactor, hotfix, docs)에 `크기` 줄

### 스킬과 리뷰어

- 보일러플레이트 `> Skip 조건: 없음 (필수 Phase)` 46줄 삭제, 15줄 이하 출력 템플릿 7개를 SKILL.md에 인라인 (H5)
- 스킬 description에서 Boundary 줄을 본문으로 옮겨 목록 비용을 줄였다
- `conversation-feedback` → `harness/optional/user-skills/` (사용자 범위 설치용) (H5)
- 리뷰어 공통 형식을 `review-format` 스킬로 빼고 에이전트 `skills:`로 미리 로드한다 (H2). 다섯 벌 복사본 삭제
- 리뷰어 모델: logic, stats, compliance는 opus, spec과 security는 sonnet (H2)
- `open-pr`이 변경 요약을 한 번 만들어 리뷰어에게 넘기고, 리뷰어를 병렬로 부르고, 판정을 기록한다 (H2, G6)
- 리뷰어 보정: 테스트 통과만으로 통과시키지 않는다, 뼈대와 스텁은 높음, 센서가 잡는 것은 반복하지 않는다
- logic-reviewer에 "요구사항에 없는 추상화, 새 의존성" 점검 (Ponytail 대신)

### 설치 안내 (harness/README.md)

- `.gitignore`에 `.claude/logs/`
- 브랜치 보호 명령 (B4)
- 골격 이슈에서 할 것: ArchitectureTest 설치, Java LSP 플러그인 (G4)
- 샌드박스가 네이티브 Windows를 지원하지 않는다는 점과 WSL2 전환 시 대안
- "걷어내는 규칙"과 외부 도구 도입 기준

### 하지 않은 것

- Spotless를 편집마다 돌리지 않는다. Gradle 기동 비용이 커서 `commit-push`에서 한 번 (G4)
- 스킬을 `context: fork`로 나누지 않았다. 대화형 스킬을 서브에이전트로 옮기면 사용자 확인 흐름이 끊긴다. 세션 모델 운용으로 대신한다 (B2)
- 사이드 이펙트 스킬에 `disable-model-invocation`을 걸지 않았다. "커밋해줘" 같은 자연어 호출을 유지하고, 각 스킬이 실행 전 사용자 확인을 받는다
