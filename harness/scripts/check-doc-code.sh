#!/usr/bin/env bash
# 문서-코드 정합 센서: 코드의 REQ 태그(// REQ-…, @Tag("REQ-…"))가 추적표와 맞는지 검사한다.
#   추적표에 없는 ID, 폐기된 ID를 가리키면 실패
#   재검토 상태 ID를 가리키면 경고만 (명세가 바뀌어 옛 기준일 수 있는 코드)
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
req=.claude/spec/requirements.md
[[ -f $req ]] || { echo "doc-code: 추적표 없음"; exit 1; }

declare -A status
while IFS='|' read -r _ id _ _ _ st _; do
  id=$(echo "$id" | xargs); st=$(echo "$st" | xargs)
  [[ "$id" =~ ^REQ-[A-Z]+-[0-9]+$ ]] && status[$id]="$st"
done < <(tr -d '\r' < "$req")

files=$(git ls-files --cached --others --exclude-standard 2>/dev/null | grep -E '/src/(main|test|integrationTest)/|^research/' || true)
[[ -z "$files" ]] && { echo "doc-code: 검사할 코드 없음"; exit 0; }

fail=0; warn=0
while IFS= read -r hit; do
  loc="${hit%%:REQ-*}"; id=$(echo "$hit" | grep -oE 'REQ-[A-Z]+-[0-9]+$')
  st="${status[$id]:-}"
  if [[ -z "$st" ]]; then echo "  $loc: $id 는 추적표에 없습니다"; fail=1
  elif [[ "$st" == "폐기" ]]; then echo "  $loc: $id 는 폐기된 요구사항입니다"; fail=1
  elif [[ "$st" == "재검토" ]]; then echo "  경고 $loc: $id 는 재검토 중입니다 (명세 변경 반영 필요)"; warn=$((warn+1))
  fi
done < <(echo "$files" | xargs grep -noE 'REQ-[A-Z]+-[0-9]+' 2>/dev/null | sed -E 's/^([^:]+:[0-9]+):.*(REQ-[A-Z]+-[0-9]+)$/\1:\2/')

[[ $fail -eq 0 ]] && echo "doc-code: OK (재검토 경고 $warn)" || { echo "doc-code: FAIL"; exit 1; }
