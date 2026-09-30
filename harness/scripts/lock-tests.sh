#!/usr/bin/env bash
# 먼저 쓴 테스트 잠금 (G1, B1).
#   lock-tests.sh             현재 브랜치 계획서의 "먼저" 행 테스트를 잠근다
#   lock-tests.sh --unlock    잠금을 푼다
#
# 잠금은 "사용자가 먼저 쓴 테스트를 확인했다"는 표시다. 에이전트가 스스로 부르면 pre-bash 훅이 사용자 확인을 요청한다.
# 잠금 파일(PLAN-{번호}.lock)에 경로와 git blob 해시를 남긴다. 보호와 사후 검사는 계획서 표가 아니라 이 파일을 본다.
# 그래서 계획서 표의 순서나 경로를 고쳐도 보호가 풀리지 않는다.
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"

branch="${GITHUB_HEAD_REF:-$(git branch --show-current 2>/dev/null)}"
issue=$(printf '%s' "$branch" | sed -nE 's#^[a-z]+/([0-9]+)-.*#\1#p')
[[ -n "$issue" ]] || { echo "lock-tests: 브랜치($branch)에서 이슈 번호를 찾지 못했습니다"; exit 1; }
plan=".claude/resources/plans/PLAN-${issue}.md"
lock=".claude/resources/plans/PLAN-${issue}.lock"
[[ -f $plan ]] || { echo "lock-tests: 계획서 없음 ($plan)"; exit 1; }

set_line() { sed -i -E "s/^> 먼저 테스트 잠금:.*/> 먼저 테스트 잠금: $1/" "$plan"; }

if [[ "${1:-}" == "--unlock" ]]; then
  rm -f "$lock"; set_line "아직"
  echo "lock-tests: 잠금 해제 ($plan)"; exit 0
fi

# 계획서 "## 검증" 절의 표에서 순서가 "먼저"인 행: | REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
rows=$(tr -d '\r' < "$plan" | awk '
  /^## 검증/ {s=1; next}
  /^## / && s {s=0}
  s && /^\|/ {
    n=split($0, c, "|"); req=c[2]; order=c[4]; file=c[5]
    gsub(/^[ \t]+|[ \t]+$/, "", req); gsub(/^[ \t]+|[ \t]+$/, "", order); gsub(/[ \t`]/, "", file)
    if (order == "먼저" && file != "") print file "\t" req
  }')
[[ -n "$rows" ]] || { echo "lock-tests: 검증 표에 순서가 '먼저'인 행이 없습니다"; exit 1; }

missing=0; out="# 먼저 테스트 잠금 $(date +%F). 경로<TAB>git blob 해시<TAB>REQ. 직접 고치지 않는다 (lock-tests.sh)"$'\n'
while IFS=$'\t' read -r path req; do
  if [[ ! -f "$path" ]]; then echo "  없음: $path ($req)"; missing=1; continue; fi
  out+="$path"$'\t'"$(git hash-object "$path")"$'\t'"$req"$'\n'
done <<< "$rows"
[[ $missing -eq 0 ]] || { echo "lock-tests: 계획서의 먼저 테스트 파일이 없습니다. 검증 표의 경로를 실제 경로로 고친 뒤 다시 잠그세요"; exit 1; }

printf '%s' "$out" > "$lock"
set_line "$(date +%F)"
echo "lock-tests: $(grep -cv '^#' "$lock")개 잠금 → $lock"
