#!/bin/bash
# PreToolUse(Bash) 디스패처. settings.json의 deny가 막지 못하는 변형과 맥락 의존 명령을 처리한다.
#   DENY : 되돌릴 수 없이 파괴적인 명령, 시크릿 노출           -> 즉시 차단
#   ASK  : 정당한 사용도 있지만 확인이 필요한 명령             -> 사용자 확인
# 검사 순서: dangerous → secret → harness 대상 쓰기 → 잠긴 테스트 쓰기 → 테스트 잠금
#
# 명령 문자열 패턴은 모든 변형을 막을 수 없다. 여기서 놓친 것은 사후 센서(check-test-lock.sh, CI)와
# 서버 쪽 브랜치 보호가 잡는다. 패턴을 끝없이 늘리지 않는다.

HOOK_NAME=pre-bash
command -v jq >/dev/null 2>&1 || { echo "차단됨: jq가 없어 안전 검사를 수행할 수 없습니다." >&2; exit 2; }
source "$(dirname "${BASH_SOURCE[0]}")/_lib.sh" 2>/dev/null \
  || { echo "차단됨: _lib.sh를 찾을 수 없어 안전 검사를 수행할 수 없습니다." >&2; exit 2; }

INPUT=$(cat)
CMD=$(jq -r '.tool_input.command // empty' <<<"$INPUT")
[ -z "$CMD" ] && exit 0

# ── 읽기 전용 명령 빠른 통과 ───────────────────────────────
# 아래 검사는 grep을 20번 넘게 띄워 Git Bash에서 한 번에 약 0.9초가 걸린다 (#8).
# 한 줄짜리 git 조회와 ls는 그 비용을 건너뛴다. 연결(; & |), 리다이렉트(< >), 치환($ `),
# 줄바꿈이 있으면 빠른 통과 대상이 아니다.
# git fetch는 넣지 않는다. --upload-pack 값이 셸 명령으로 실행되고, 네트워크 대기가 훅보다 길어 이득도 없다.
# 파일을 쓰거나(--output), 저장소 밖 파일을 읽거나(--no-index), 외부 명령을 실행하는(--ext-diff) 옵션도 뺀다.
# git은 긴 옵션의 앞부분만 써도 받아 주므로 앞부분으로 거른다.
# .env를 빼는 것은 보수적인 처리일 뿐 시크릿 보호 장치가 아니다. git과 ls를 통한 시크릿 읽기는
# 아래 전체 검사도 막지 않는다. 시크릿 보호는 settings.json deny와 pre-file.sh가 맡는다.
FAST_RE='^(git (status|log|diff|show|branch|rev-parse)|ls|pwd)( [^;&|<>`$]*)?$'
FAST_EXCLUDE='--ou|--no-i|--ext|--upl|\.env'
if [[ "$CMD" =~ $FAST_RE && "$CMD" != *$'\n'* && ! "$CMD" =~ $FAST_EXCLUDE ]]; then
  exit 0
fi

# 공백을 정규화해 "DROP   DATABASE" 같은 다중 공백 우회를 막는다
NORM=$(printf '%s' "$CMD" | tr '[:upper:]' '[:lower:]' | tr -s '[:space:]' ' ')
has() { grep -qE "$1" <<<"$NORM"; }
SHORT="${CMD:0:120}"

# ── dangerous: DENY ───────────────────────────────────────
grep -qF ':(){ :|:& };:' <<<"$NORM" && decide deny dangerous "$SHORT" "포크밤으로 의심되는 명령입니다."
has '(>|of=) *\/dev\/(sd[a-z]|nvme|r?disk)' && decide deny dangerous "$SHORT" "디스크 디바이스에 직접 쓰는 명령입니다."
has 'mkfs(\.| )' && decide deny dangerous "$SHORT" "파일시스템을 새로 만드는 명령입니다."
has 'rm +-[a-z]*r[a-z]* +(-[a-z]+ +)*(/|~/?|\$home/?)(\*|[[:space:]]|$)' \
  && decide deny dangerous "$SHORT" "루트나 홈 디렉터리를 재귀 삭제하는 것으로 의심되는 명령입니다."

# ── secret: DENY ──────────────────────────────────────────
SECRET_MSG="값이 필요하면 사용자에게 셸 환경변수로 주입해 달라고 요청하세요 (절대 규칙 F)."
STRIPPED=$(printf '%s' "$CMD" | sed 's/\.env\.example//g')
grep -qE '(cat|less|more|head|tail|bat|grep|rg|source|cp|mv|scp|base64|xxd|sed|awk|jq|type|strings|od|python[0-9]*|node)[[:space:]].*\.env([[:space:]]|$|\.|"|'"'"')' <<<"$STRIPPED" \
  && decide deny secret "$SHORT" "명령에서 .env 파일을 읽거나 옮기는 것은 금지입니다. $SECRET_MSG"
grep -qE '(^|[;&|][[:space:]]*)(printenv|env|set|export -p)[[:space:]]*($|[;&|])' <<<"$CMD" \
  && decide deny secret "$SHORT" "환경변수 전체 출력은 금지입니다. $SECRET_MSG"
grep -qE '(echo|printf)[[:space:]].*\$\{?(DART|KIS|TELEGRAM|ADMIN_BOT|LLM|ANTHROPIC|OPENAI|DB)_' <<<"$CMD" \
  && decide deny secret "$SHORT" "시크릿 환경변수 값 출력은 금지입니다. $SECRET_MSG"
grep -qE 'docker( |-)compose .*config( |$)|docker inspect' <<<"$CMD" \
  && decide deny secret "$SHORT" "compose config, docker inspect는 주입된 시크릿 값을 출력합니다. $SECRET_MSG"

# ── dangerous: ASK ────────────────────────────────────────
if has '(psql|mysql|mariadb|docker exec)'; then
  has 'drop +(database|table|schema)|truncate table' && decide ask dangerous "$SHORT" "DB 클라이언트에서 DROP/TRUNCATE가 감지되었습니다."
fi
has 'chmod' && has '777' && decide ask dangerous "$SHORT" "권한을 777로 바꾸는 명령입니다."
has 'rm +-[a-z]*r[a-z]*( |$)|rm +--recursive' && decide ask dangerous "$SHORT" "재귀 삭제(rm -r 계열) 명령입니다. 대상 경로를 확인하세요."
has 'find .*-delete|xargs .*rm' && decide ask dangerous "$SHORT" "find/xargs를 통한 일괄 삭제 명령입니다."
has 'git push .*[[:space:]]\+[a-z0-9]|git push .*(--force|-f( |$))|git push .*:(main|develop)( |$)' \
  && decide ask dangerous "$SHORT" "force push 또는 main/develop 직접 푸시로 보입니다. 서버 브랜치 보호가 최종 방어선이지만 먼저 확인합니다."
has 'git clean' && decide ask dangerous "$SHORT" "git clean은 추적되지 않는 파일을 지웁니다."
# 빠른 통과에서 뺀 옵션을 여기서 실제로 확인한다 (#8). allow의 git diff*, git log*, git fetch*가
# 이 옵션까지 확인 없이 실행하기 때문이다. 앞부분만 써도 git이 받아 주므로 앞부분으로 거른다.
#   --output: 파일 쓰기 / --upload-pack: 셸 명령 실행 / --ext-diff: 외부 diff 명령 실행 / --no-index: 저장소 밖 파일 읽기
has '(^|[;&|[:space:]])git( +[^;&|]*)? +--(ou|upl|ext|no-i)' \
  && decide ask dangerous "$SHORT" "파일을 쓰거나 외부 명령을 실행하는 git 옵션(--output, --upload-pack, --ext-diff, --no-index)입니다."
has 'flyway ?(clean|repair)' && decide ask dangerous "$SHORT" "Flyway 파괴적 태스크(clean/repair)입니다."

# 쓰기 연산의 "대상"으로 경로가 올 때만 확인한다 (verify-fast.sh 2>&1 처럼 실행만 하는 '>'는 통과)
WRITE_OPS='(sed +-i|tee( +-a)?|>>?|mv |cp |rm |chmod |truncate |git (mv|rm|checkout|restore) )'
writes_to() { grep -qE "${WRITE_OPS}[^|;&]*($1)" <<<"$CMD"; }

# 명령 어딘가에 db/migration과 '>'가 따로 있기만 해도 걸리던 오탐을 없앤다 (#8).
# 쓰기 연산 바로 뒤에 마이그레이션 경로가 올 때만 확인한다.
writes_to 'db/migration' && decide ask migration "$SHORT" "적용된 마이그레이션은 불변입니다. 새 버전 파일로 추가하세요."
# 폴더로 먼저 들어간 뒤 상대 경로로 쓰는 경우 (cd .../db/migration && sed -i ... V1__x.sql)
# 2>/dev/null, 2>&1은 쓰기가 아니므로 빼고 본다. 역슬래시 경로도 받는다.
# 한계: 같은 명령 안의 cd만 본다. 이전 호출에서 cd한 위치에서 쓰는 경우, cd 뒤 다른 폴더로 나가서 쓰는 경우는
# 구분하지 못한다. 파일 편집은 pre-file.sh가 막고, 운영에서는 Flyway 체크섬이 마지막에 잡는다.
if grep -qE '(^|[;&|[:space:]])(cd|pushd) +[^;&|]*db[/\\]migration' <<<"$CMD" \
   && grep -qE "$WRITE_OPS" <<<"$(sed -E 's/[0-9]?>(&[0-9]|[[:space:]]*\/dev\/null)//g' <<<"$CMD")"; then
  decide ask migration "$SHORT" "마이그레이션 폴더에서 쓰기 명령을 실행합니다. 적용된 마이그레이션은 불변입니다. 새 버전 파일로 추가하세요."
fi

# ── harness 대상 쓰기: ASK ────────────────────────────────
PROTECTED='\.claude/(hooks|settings)|harness/scripts/(check-[a-z-]+|verify-fast|lock-tests|log-review|harness-stats)\.sh|harness/boundaries\.conf|forbidden-words\.txt|workflows/harness\.yml|PLAN-[0-9]+\.lock'
writes_to "$PROTECTED" && decide ask harness "$SHORT" "하네스 장치(훅, 설정, 센서, 금지어, 테스트 잠금)를 셸로 바꾸는 명령입니다. 사용자 승인이 필요합니다."

# ── 잠긴 테스트 쓰기: ASK ─────────────────────────────────
ISSUE=$(current_issue)
if [ -n "$ISSUE" ]; then
  while IFS= read -r path; do
    [ -z "$path" ] && continue
    esc=$(printf '%s' "$path" | sed 's/[.[\*^$()+?{|]/\\&/g')
    writes_to "$esc" && decide ask test-lock "$path" "잠긴 먼저 테스트($path)를 셸로 바꾸는 명령입니다. 구현을 테스트에 맞추세요."
  done < <(locked_tests "$ISSUE")
fi

# ── 테스트 잠금과 해제: ASK ───────────────────────────────
# 잠금은 사람이 먼저 쓴 테스트를 확인했다는 표시다. 에이전트가 스스로 걸거나 풀지 않는다 (G1).
if grep -qE 'lock-tests\.sh' <<<"$CMD"; then
  if grep -qE -- '--unlock' <<<"$CMD"; then
    decide ask test-lock "$SHORT" "먼저 테스트 잠금을 해제합니다. 해제 이유를 사용자에게 설명했나요?"
  fi
  decide ask test-lock "$SHORT" "먼저 쓴 테스트를 잠급니다. 사용자가 테스트 목록과 REQ별 시나리오를 확인하고 잠그라고 했나요?"
fi

exit 0
