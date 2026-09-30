#!/usr/bin/env bash
# 강제 수단 센서 (G2): CLAUDE.md가 "강제"라고 적은 장치가 실제로 있는지 확인한다.
# 골격 전(settings.gradle.kts 없음)에는 검사하지 않는다. 골격 이후에 없으면 실패한다.
# "예정" 장치가 생기면 여기 한 줄을 추가하고 CLAUDE.md 표기를 "강제"로 바꾼다.
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
[[ -f settings.gradle.kts ]] || { echo "enforcement: 골격 전"; exit 0; }

files=$(git ls-files --cached --others --exclude-standard 2>/dev/null)
fail=0
need() {   # need {설명} {경로 정규식} {조치}
  grep -qE "$2" <<<"$files" || { echo "  없음: $1 - $3"; fail=1; }
}

need "ArchitectureTest (모듈 경계, 인자 없는 now() 금지)" '/src/test/java/.*/ArchitectureTest\.java$' \
  "harness/templates/ArchitectureTest.java를 app-server의 src/test로 옮긴다"
need "금지어 목록" '^common/src/main/resources/compliance/forbidden-words\.txt$' "단일 출처 파일을 복구한다"

[[ $fail -eq 0 ]] && echo "enforcement: OK" || { echo "enforcement: FAIL"; exit 1; }
