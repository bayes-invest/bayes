#!/usr/bin/env bash
# 잠긴 테스트 센서 (B1): 현재 브랜치의 잠긴 먼저 테스트가 잠금 이후 바뀌었는지 해시로 확인한다.
# 훅은 Edit/Write와 흔한 셸 쓰기만 본다. 그 밖의 경로(스크립트 실행, IDE 편집 등)로 바뀐 것은 여기서 잡는다.
# 사용자 승인을 받고 고쳤다면 lock-tests.sh로 다시 잠근다. 잠금 파일이 없으면 검사하지 않는다.
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"

branch="${GITHUB_HEAD_REF:-$(git branch --show-current 2>/dev/null)}"
issue=$(printf '%s' "$branch" | sed -nE 's#^[a-z]+/([0-9]+)-.*#\1#p')
lock=".claude/resources/plans/PLAN-${issue}.lock"
[[ -n "$issue" && -f "$lock" ]] || { echo "test-lock: 잠금 없음"; exit 0; }

fail=0; n=0
while IFS=$'\t' read -r path hash req; do
  [[ -z "$path" || "$path" == \#* ]] && continue
  n=$((n+1))
  if [[ ! -f "$path" ]]; then echo "  $path ($req): 잠긴 테스트가 사라졌습니다"; fail=1
  elif [[ "$(git hash-object "$path")" != "$hash" ]]; then echo "  $path ($req): 잠긴 뒤 바뀌었습니다"; fail=1
  fi
done < <(tr -d '\r' < "$lock")

[[ $fail -eq 0 ]] && echo "test-lock: OK ($n개)" || { echo "test-lock: FAIL - 구현을 테스트에 맞추세요. 사용자가 승인한 변경이면 lock-tests.sh로 다시 잠급니다"; exit 1; }
