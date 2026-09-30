#!/usr/bin/env bash
# 리뷰어 판정 기록 (G6). open-pr이 리뷰어마다 한 번 부른다.
#   log-review.sh {리뷰어} {통과|수정 필요|사용자 결정 필요} {지적 수} [{높음 수}]
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
[[ $# -ge 3 ]] || { echo "사용: log-review.sh 리뷰어 판정 지적수 [높음수]"; exit 1; }
mkdir -p .claude/logs
printf '%s\topen-pr\t%s\t%s\t지적 %s, 높음 %s\n' "$(date +%F)" "$2" "$1" "$3" "${4:-0}" >> .claude/logs/harness.tsv
