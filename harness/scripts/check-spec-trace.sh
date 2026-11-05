#!/usr/bin/env bash
# 요구사항 추적 센서: 상태가 DONE이고 검증 방법이 테스트 계층인 REQ가 테스트 코드에 태그로 없으면 실패한다.
#   --report  커버리지 요약만 출력 (실패하지 않음)
# 테스트 파일의 REQ 태그를 한 번만 모아 조회한다 (REQ 행마다 전체 테스트를 grep하지 않는다).
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
req=.claude/spec/requirements.md
[[ -f $req ]] || { echo "spec-trace: 추적표 없음"; exit 1; }

TEST_LAYERS='단위|골든|계약|저장소|통합|배치|아키텍처|교차검증'
declare -A tagged
while IFS= read -r id; do tagged[$id]=1; done < <(
  git ls-files -z --cached --others --exclude-standard 2>/dev/null \
    | grep -zE '/src/(test|integrationTest)/|^research/tests/' \
    | xargs -0 -r grep -ohE '"REQ-[A-Z]+-[0-9]+"' 2>/dev/null | tr -d '"' | sort -u)

# 표 파싱은 awk 한 번으로 한다. 줄마다 echo | xargs로 공백을 지우면 Git Bash에서 프로세스가
# 수천 개 떠서 수 분이 걸리고 Stop 훅 제한 시간을 넘긴다 (#8).
# 출력: REQ 행만 "ID \t 검증 \t 상태" (2, 5, 6번째 칸, 앞뒤 공백 제거)
req_rows() {
  awk -F'|' '{
    gsub(/\r/, "")
    id = $2; v = $5; s = $6
    gsub(/^[ \t]+|[ \t]+$/, "", id); gsub(/^[ \t]+|[ \t]+$/, "", v); gsub(/^[ \t]+|[ \t]+$/, "", s)
    if (id ~ /^REQ-[A-Z]+-[0-9]+$/) print id "\t" v "\t" s
  }' "$1"
}

total=0; traced=0; fail=0
while IFS=$'\t' read -r id verify status; do
  [[ -n "$id" ]] || continue
  [[ "$status" == "폐기" ]] && continue
  total=$((total+1))
  if [[ -n "${tagged[$id]:-}" ]]; then traced=$((traced+1))
  elif [[ "$status" == "DONE" && "$verify" =~ ^($TEST_LAYERS)$ ]]; then
    echo "  $id: DONE인데 @Tag(\"$id\")가 붙은 테스트가 없습니다"; fail=1
  fi
done < <(req_rows "$req")

if [[ $total -eq 0 ]]; then echo "spec-trace: 추적표가 비어 있음 (sync-spec 전)"; exit 0; fi
echo "spec-trace: 테스트로 추적되는 요구사항 $traced / $total"
[[ "${1:-}" == "--report" ]] && exit 0
[[ $fail -eq 0 ]] || { echo "spec-trace: FAIL"; exit 1; }
