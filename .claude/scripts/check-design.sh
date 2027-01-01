#!/usr/bin/env bash
# 디자인 기준 센서: docs/DESIGN.md 앞머리의 토큰 참조가 깨졌거나 컴포넌트의 글자 대비가 모자라면 실패한다.
#   check-design.sh [파일]   (기본 docs/DESIGN.md)
# 쓰이지 않는 토큰 같은 나머지 경고는 실패로 보지 않는다
set -uo pipefail
file="${1:-docs/DESIGN.md}"
[[ -f "$file" ]] || { echo "design: 파일 없음 ($file)"; exit 1; }
json=$(npx --yes --ignore-scripts @google/design.md@0.5.0 lint "$file" 2>/dev/null)
node -e '
let r; try { r = JSON.parse(process.argv[1]); } catch { console.log("design: 검사 도구가 결과를 내지 못했다"); process.exit(1); }
if (!Array.isArray(r.findings) || !r.findings.some((f) => f.rule === "token-summary")) { console.log("design: 토큰을 읽지 못했다"); process.exit(1); }
const bad = r.findings.filter((f) => f.severity === "error" || (f.severity === "warning" && /contrast/.test(f.rule)));
for (const f of bad) console.log("  " + (f.path || "") + " " + f.message);
console.log(bad.length ? "design: FAIL" : "design: OK");
process.exit(bad.length ? 1 : 0);
' "$json"
