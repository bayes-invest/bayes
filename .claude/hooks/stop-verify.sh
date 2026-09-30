#!/bin/bash
# Stop hook: 이번 턴에 파일을 바꿨을 때만 빠른 센서(verify-fast)를 돌린다 (H4).
# 질문만 한 턴이나 이전 턴부터 남아 있던 변경에는 돌지 않는다. 표시는 post-edit.sh가 남긴다.
# 실패하면 한 번만 되돌려 보낸다(stop_hook_active로 반복 방지). Gradle은 돌리지 않는다.

HOOK_NAME=stop-verify
command -v jq >/dev/null 2>&1 || { echo "경고: jq 없음, $(basename "$0") 건너뜀" >&2; exit 0; }
source "$(dirname "${BASH_SOURCE[0]}")/_lib.sh" 2>/dev/null || exit 0

INPUT=$(cat)
cd "${CLAUDE_PROJECT_DIR:-.}" 2>/dev/null || exit 0
DIRTY=.claude/logs/.turn-dirty

[ "$(jq -r '.stop_hook_active // false' <<<"$INPUT")" = "true" ] && { rm -f "$DIRTY"; exit 0; }
[ -s "$DIRTY" ] || exit 0
[ -f harness/scripts/verify-fast.sh ] || { rm -f "$DIRTY"; exit 0; }

OUT=$(bash harness/scripts/verify-fast.sh 2>&1)
RC=$?
rm -f "$DIRTY"
[ $RC -eq 0 ] && exit 0

log_decision block verify-fast "$(grep -m3 -E 'FAIL|^  ' <<<"$OUT" | tr '\n' ' ')"
# 실패한 줄만 돌려준다. 통과한 센서의 OK 줄은 컨텍스트를 채울 뿐이다.
FAILS=$(grep -E '^  |FAIL' <<<"$OUT" | tail -n 40)
jq -n --arg r "$FAILS" \
  '{decision: "block", reason: ("verify-fast 실패. 원인을 고친 뒤 끝내세요. 이번 작업과 무관한 기존 실패거나 의도한 예외라면 사용자에게 설명하세요.\n" + $r)}'
exit 0
