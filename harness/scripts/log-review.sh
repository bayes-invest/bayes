#!/usr/bin/env bash
# 리뷰어 판정 기록 (G6). open-pr이 리뷰어마다 한 번 부른다.
#   log-review.sh {리뷰어} {통과|수정 필요|사용자 결정 필요} {지적 수} [{높음 수}]
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
[[ $# -ge 3 ]] || { echo "사용: log-review.sh 리뷰어 판정 지적수 [높음수]"; exit 1; }
# 이름이나 판정 표기가 섞이면(logic / logic-reviewer, 수정필요 / 수정 필요) harness-stats.sh 집계가 쪼개진다 (#8)
case "$1" in
  logic-reviewer|spec-reviewer|compliance-reviewer|stats-reviewer|security-reviewer) ;;
  *) echo "리뷰어 이름은 .claude/agents/의 에이전트 이름이어야 합니다 (예: logic-reviewer): $1"; exit 1 ;;
esac
case "$2" in
  통과|"수정 필요"|"사용자 결정 필요") ;;
  *) echo "판정은 '통과', '수정 필요', '사용자 결정 필요' 중 하나여야 합니다 (review-format): $2"; exit 1 ;;
esac
[[ "$3" =~ ^[0-9]+$ && "${4:-0}" =~ ^[0-9]+$ ]] || { echo "지적 수와 높음 수는 숫자여야 합니다"; exit 1; }
mkdir -p .claude/logs
printf '%s\topen-pr\t%s\t%s\t지적 %s, 높음 %s\n' "$(date +%F)" "$2" "$1" "$3" "${4:-0}" >> .claude/logs/harness.tsv
