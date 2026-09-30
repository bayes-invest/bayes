#!/bin/bash
# PostToolUse(Edit|Write): 편집 직후의 가장 싼 피드백 (G4, keep quality left)
#   1. 이번 턴에 파일을 바꿨다는 표시를 남긴다. stop-verify.sh는 표시가 있을 때만 돈다 (H4)
#   2. 사용자 노출 파일이면 그 파일만 금지어 검사를 돌리고, 실패할 때만 결과를 컨텍스트로 돌려준다
# 성공하면 아무것도 출력하지 않는다. 막지 않는다 (PostToolUse는 이미 실행된 뒤다).

HOOK_NAME=post-edit
command -v jq >/dev/null 2>&1 || exit 0
source "$(dirname "${BASH_SOURCE[0]}")/_lib.sh" 2>/dev/null || exit 0

INPUT=$(cat)
FP=$(norm_path "$(jq -r '.tool_input.file_path // empty' <<<"$INPUT")")
[ -z "$FP" ] && exit 0
ROOT="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$ROOT" 2>/dev/null || exit 0
REL=$(rel_path "$FP")

mkdir -p .claude/logs 2>/dev/null && printf '%s\n' "$REL" >> .claude/logs/.turn-dirty

case "$REL" in
  */src/main/resources/templates/*|*/src/main/resources/prompts/*|*fallback*.yml|*messages*.properties|\
  modules/module-notifier/src/main/java/*|modules/module-summary/src/main/java/*)
    [ -f harness/scripts/check-compliance.sh ] || exit 0
    if ! OUT=$(bash harness/scripts/check-compliance.sh --file "$REL" 2>&1); then
      log_decision context compliance "$REL"
      jq -n --arg c "문구 센서가 방금 편집한 파일에서 문제를 찾았습니다. 금지어를 목록에서 지우지 말고 중립 표현으로 바꾸세요 (compliance.md).
$OUT" '{hookSpecificOutput: {hookEventName: "PostToolUse", additionalContext: $c}}'
    fi
    ;;
esac

exit 0
