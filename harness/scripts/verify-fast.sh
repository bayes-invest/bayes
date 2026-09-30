#!/usr/bin/env bash
# 빠른 센서 묶음. Stop 훅, commit-push, CI(harness.yml)가 부른다. Gradle은 돌리지 않는다.
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
d="$(dirname "$0")"; rc=0
bash "$d/check-compliance.sh"  || rc=1
bash "$d/check-boundaries.sh"  || rc=1
bash "$d/check-spec-trace.sh"  || rc=1
bash "$d/check-doc-code.sh"    || rc=1
bash "$d/check-test-lock.sh"   || rc=1
bash "$d/check-enforcement.sh" || rc=1
[[ $rc -eq 0 ]] && echo "verify-fast: OK" || echo "verify-fast: FAIL"
exit $rc
