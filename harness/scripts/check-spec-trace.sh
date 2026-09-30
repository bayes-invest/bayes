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

total=0; traced=0; fail=0
while IFS='|' read -r _ id _ _ verify status _; do
  id=$(echo "$id" | xargs); verify=$(echo "$verify" | xargs); status=$(echo "$status" | xargs)
  [[ "$id" =~ ^REQ-[A-Z]+-[0-9]+$ ]] || continue
  [[ "$status" == "폐기" ]] && continue
  total=$((total+1))
  if [[ -n "${tagged[$id]:-}" ]]; then traced=$((traced+1))
  elif [[ "$status" == "DONE" && "$verify" =~ ^($TEST_LAYERS)$ ]]; then
    echo "  $id: DONE인데 @Tag(\"$id\")가 붙은 테스트가 없습니다"; fail=1
  fi
done < <(tr -d '\r' < "$req")

if [[ $total -eq 0 ]]; then echo "spec-trace: 추적표가 비어 있음 (sync-spec 전)"; exit 0; fi
echo "spec-trace: 테스트로 추적되는 요구사항 $traced / $total"
[[ "${1:-}" == "--report" ]] && exit 0
[[ $fail -eq 0 ]] || { echo "spec-trace: FAIL"; exit 1; }
