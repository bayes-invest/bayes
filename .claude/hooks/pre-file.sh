#!/bin/bash
# PreToolUse(Read|Edit|Write|Grep) 디스패처. 입력 JSON을 한 번만 파싱하고 검사를 차례로 부른다.
# Windows Git Bash는 프로세스 생성이 느려서, 검사마다 훅을 따로 두면 편집 한 번에 bash와 jq가 여러 번 뜬다 (H3).
#
# 검사 순서 (먼저 결정이 난 검사에서 끝난다):
#   1. secret      시크릿 파일 읽기, 쓰기, 검색 차단               (Read, Edit, Write, Grep)
#   2. migration   origin/main에 있는 Flyway 파일 수정 차단        (Edit, Write)
#   3. harness     훅, 설정, 센서, 금지어, 잠금 파일 변경은 확인    (Edit, Write. 일반 도구 스크립트는 제외)
#   4. test-lock   잠긴 먼저 테스트와 계획서 잠금 줄 변경은 확인    (Edit, Write)
# exit 0 + 출력 없음 = 허용

HOOK_NAME=pre-file
command -v jq >/dev/null 2>&1 || { echo "차단됨: jq가 없어 안전 검사를 수행할 수 없습니다." >&2; exit 2; }
source "$(dirname "${BASH_SOURCE[0]}")/_lib.sh" 2>/dev/null \
  || { echo "차단됨: _lib.sh를 찾을 수 없어 안전 검사를 수행할 수 없습니다." >&2; exit 2; }

INPUT=$(cat)
TOOL=$(jq -r '.tool_name // empty' <<<"$INPUT")
FP=$(jq -r '.tool_input.file_path // .tool_input.path // empty' <<<"$INPUT")
FP=$(norm_path "$FP")
REL=$(rel_path "$FP")

# ── 1. secret ─────────────────────────────────────────────
SECRET_PATH='(^|/)\.env($|\.[A-Za-z0-9_-]+$)|\.pem$|\.p12$|(^|/)id_(rsa|ed25519|ecdsa)|(^|/)secrets(/|$)'
is_secret() { grep -qE '\.env\.example$' <<<"$1" && return 1; grep -qE "$SECRET_PATH" <<<"$1"; }
SECRET_MSG="값이 필요하면 사용자에게 셸 환경변수로 주입해 달라고 요청하세요 (절대 규칙 F)."

if [ -n "$FP" ] && is_secret "$FP"; then
  decide deny secret "$REL" "시크릿 파일($REL) 접근은 금지입니다. $SECRET_MSG"
fi
if [ "$TOOL" = "Grep" ]; then
  GLOB=$(jq -r '.tool_input.glob // empty' <<<"$INPUT")
  if [ -n "$GLOB" ] && grep -qE '\.env|\.pem|id_(rsa|ed25519)|secrets' <<<"$GLOB" && ! grep -qE '\.env\.example' <<<"$GLOB"; then
    decide deny secret "grep glob $GLOB" "시크릿 파일을 대상으로 한 검색은 금지입니다. $SECRET_MSG"
  fi
fi

[ "$TOOL" = "Edit" ] || [ "$TOOL" = "Write" ] || exit 0
[ -z "$FP" ] && exit 0

# ── 2. migration ──────────────────────────────────────────
if grep -qE 'db/migration/V[0-9]+__.*\.sql$' <<<"$FP"; then
  MIG_MSG="적용됐을 수 있는 Flyway 마이그레이션은 불변입니다. 새 버전 파일을 추가하세요 (migration.md)."
  if [ -z "$CLAUDE_PROJECT_DIR" ]; then
    # 기준 디렉터리를 모르면 origin/main 대조가 실패한 뒤 그대로 통과(fail-open)할 수 있다. 보수적으로 막는다.
    [ -f "$FP" ] && decide deny migration "$REL" "CLAUDE_PROJECT_DIR가 비어 기준을 확인할 수 없습니다. $MIG_MSG"
  elif git -C "$CLAUDE_PROJECT_DIR" rev-parse --verify -q origin/main >/dev/null 2>&1; then
    git -C "$CLAUDE_PROJECT_DIR" cat-file -e "origin/main:$REL" 2>/dev/null \
      && decide deny migration "$REL" "origin/main에 있는 파일입니다. $MIG_MSG"
  else
    [ -f "$FP" ] && decide deny migration "$REL" "origin/main을 확인할 수 없어 기존 파일 수정을 막습니다. $MIG_MSG"
  fi
fi

# ── 3. harness ────────────────────────────────────────────
# 에이전트가 자기 안전장치를 약하게 만드는 것을 막는다. 훅은 매 호출마다 새로 실행되므로 Edit 한 번이면 무력화된다.
# harness/scripts/에서는 센서(check-*, verify-fast), 잠금 도구, 그리고 settings.json allow로 확인 없이
# 실행되는 스크립트(log-review, harness-stats)를 지킨다. 원칙: 확인 없이 실행되는 스크립트는 반드시 보호한다.
# 보호하지 않으면 스크립트에 훅 수정 명령을 넣고 실행해 자기보호를 우회할 수 있다.
# sync-notion.py는 allow에 없어(실행할 때 확인) 보호하지 않는다 (하루 11번 확인 요청이 뜬 원인, #8).
HARNESS_PATH='\.claude/hooks/|\.claude/settings(\.local)?\.json$|(^|/)harness/scripts/(check-[a-z-]+|verify-fast|lock-tests|log-review|harness-stats)\.sh$|(^|/)harness/boundaries\.conf$|compliance/forbidden-words\.txt$|\.github/workflows/harness\.yml$|\.claude/resources/plans/PLAN-[0-9]+\.lock$'
if grep -qE "$HARNESS_PATH" <<<"$FP"; then
  decide ask harness "$REL" "하네스 장치(훅, 권한, 센서, 금지어, 테스트 잠금) 변경입니다. 센서를 약하게 만드는 변경인지, 왜 필요한지 사용자에게 먼저 설명하고 승인받으세요."
fi

# ── 4. test-lock ──────────────────────────────────────────
ISSUE=$(current_issue)
[ -z "$ISSUE" ] && exit 0
PLAN=$(plan_path "$ISSUE")
LOCK_RE='먼저 테스트 잠금:'

# 4-1. 계획서의 잠금 줄은 lock-tests.sh만 바꾼다
if [ "$REL" = "$PLAN" ]; then
  OLD=$(jq -r '.tool_input.old_string // empty' <<<"$INPUT")
  NEW=$(jq -r '.tool_input.new_string // empty' <<<"$INPUT")
  CONTENT=$(jq -r '.tool_input.content // empty' <<<"$INPUT")
  if grep -q "$LOCK_RE" <<<"$OLD$NEW"; then
    decide ask test-lock "$REL" "계획서의 잠금 줄은 harness/scripts/lock-tests.sh가 바꿉니다. 직접 고치려는 이유를 설명하고 승인받으세요."
  fi
  if [ -n "$CONTENT" ] && [ -f "$FP" ]; then
    before=$(grep -m1 "$LOCK_RE" "$FP" | tr -d '\r'); after=$(grep -m1 "$LOCK_RE" <<<"$CONTENT" | tr -d '\r')
    [ "$before" != "$after" ] && decide ask test-lock "$REL" "계획서를 다시 쓰면서 잠금 줄이 바뀝니다. 의도한 것인지 확인받으세요."
  fi
  exit 0
fi

# 4-2. 잠긴 테스트 파일 (잠금 파일 기준. 계획서 표를 고쳐도 보호가 풀리지 않는다)
while IFS= read -r path; do
  [ -z "$path" ] && continue
  if [ "$REL" = "$path" ]; then
    decide ask test-lock "$REL" "사용자가 확인하고 잠근 먼저 테스트입니다. 구현을 테스트에 맞추세요. 기대값이 REQ와 다르다고 보면 어느 REQ의 무엇이 왜 틀렸는지 설명하고 승인받으세요. 승인 후 고쳤다면 lock-tests.sh로 다시 잠급니다."
  fi
done < <(locked_tests "$ISSUE")

exit 0
