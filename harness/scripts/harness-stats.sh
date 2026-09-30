#!/usr/bin/env bash
# 하네스 효과 요약 (G6): 훅과 리뷰어가 실제로 무엇을 막고 잡았는지 센다.
#   harness-stats.sh            전체 기간
#   harness-stats.sh 2026-10    해당 달만 (날짜 접두사)
# 한 번도 발동하지 않은 장치는 제거 후보, 같은 지적이 반복되면 센서 승격 후보다 (harness/README "키워 나가는 규칙").
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
log=.claude/logs/harness.tsv
[[ -f $log ]] || { echo "기록 없음 ($log)"; exit 0; }
since="${1:-}"

rows=$(awk -F'\t' -v p="$since" 'index($1, p) == 1' "$log")
[[ -z "$rows" ]] && { echo "해당 기간 기록 없음"; exit 0; }

echo "== 장치별 결정 수 (훅 / 결정 / 검사) =="
awk -F'\t' '{print $2 "\t" $3 "\t" $4}' <<<"$rows" | sort | uniq -c | sort -rn

echo; echo "== 리뷰어 판정 (open-pr 기록) =="
awk -F'\t' '$2=="open-pr" {print $4 "\t" $3}' <<<"$rows" | sort | uniq -c | sort -rn

echo; echo "== 가장 자주 걸린 대상 10개 =="
awk -F'\t' '$2!="open-pr" {print $4 "\t" $5}' <<<"$rows" | sort | uniq -c | sort -rn | head -10

echo; echo "== 기록이 없는 검사 (제거 후보인지 확인) =="
for c in secret migration harness test-lock dangerous compliance verify-fast; do
  awk -F'\t' -v c="$c" '$4==c {f=1} END {exit !f}' <<<"$rows" || echo "  $c"
done
