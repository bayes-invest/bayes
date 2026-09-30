#!/usr/bin/env bash
# 모듈 경계 센서: build.gradle.kts의 project 의존과 라이브러리가 harness/boundaries.conf를 벗어나는지 검사한다.
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
conf=harness/boundaries.conf
[[ -f $conf ]] || { echo "boundaries: 설정 없음 ($conf)"; exit 1; }
fail=0; checked=0

while read -r pattern allowed forbidden; do
  [[ -z "${pattern:-}" || "$pattern" == \#* ]] && continue
  for dir in $pattern; do
    f="$dir/build.gradle.kts"
    [[ -f "$f" ]] || continue
    checked=$((checked+1))
    deps=$(grep -Eo 'project\("[^"]+"\)' "$f" | sed -E 's/project\("([^"]+)"\)/\1/' || true)
    for d in $deps; do
      [[ "$allowed" == "*" ]] && continue
      ok=0
      IFS=',' read -ra pats <<< "$allowed"
      for p in "${pats[@]}"; do [[ "$p" != "-" && "$d" == $p ]] && ok=1; done
      [[ $ok -eq 1 ]] || { echo "  $dir → $d : 허용되지 않은 의존 (허용: $allowed)"; fail=1; }
    done
    if [[ -n "${forbidden:-}" ]]; then
      IFS=',' read -ra libs <<< "$forbidden"
      for l in "${libs[@]}"; do
        grep -q "$l" "$f" && { echo "  $dir : 금지 라이브러리 '$l'"; fail=1; }
      done
    fi
  done
done < <(tr -d '\r' < "$conf")

if [[ -f settings.gradle.kts ]] && grep -Eq 'include\(.*research' settings.gradle.kts; then
  echo "  settings.gradle.kts : research/는 Gradle 빌드에 넣지 않는다"; fail=1
fi

if [[ $checked -eq 0 ]]; then echo "boundaries: 검사할 모듈 없음 (골격 전)"; exit 0; fi
[[ $fail -eq 0 ]] && echo "boundaries: OK ($checked개 모듈)" || { echo "boundaries: FAIL"; exit 1; }
