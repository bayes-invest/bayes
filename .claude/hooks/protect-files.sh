#!/bin/bash
# PreToolUse(Read|Edit|Write|Grep): 시크릿 파일 접근 차단, 하네스와 마이그레이션 변경은 확인
# Windows는 경로를 역슬래시로, 대소문자 구분 없이 다루므로 슬래시, 소문자로 바꾼 사본으로 비교한다.

command -v jq >/dev/null 2>&1 || { echo "차단됨: jq가 없어 안전 검사를 수행할 수 없습니다." >&2; exit 2; }

INPUT=$(cat)
TOOL=$(jq -r '.tool_name // empty' <<<"$INPUT")
FP=$(jq -r '.tool_input.file_path // .tool_input.path // empty' <<<"$INPUT")
GLOB=$(jq -r '.tool_input.glob // empty' <<<"$INPUT")
low() { tr '[:upper:]' '[:lower:]' <<<"${1//\\//}"; }
LFP=$(low "$FP"); LGLOB=$(low "$GLOB")
[ -z "$FP$GLOB" ] && exit 0

ask() {
  jq -n --arg r "$1" '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "ask", permissionDecisionReason: $r}}'
  exit 0
}

# 시크릿 (절대 규칙 F). Grep의 glob은 패턴이라 끝 앵커 없이 본다 (**/.env*, *.pem)
SECRET_RE='(^|/)\.env($|\.[a-z0-9_-]+$)|\.pem$|\.p12$|(^|/)id_(rsa|ed25519|ecdsa)|(^|/)secrets(/|$)'
is_secret() { [ -n "$1" ] && ! grep -qE '\.env\.example$' <<<"$1" && grep -qE "$SECRET_RE" <<<"$1"; }
glob_secret() { [ -n "$1" ] && ! grep -qE '\.env\.example' <<<"$1" && grep -qE '\.env|\.pem|\.p12|id_(rsa|ed25519|ecdsa)|secrets' <<<"$1"; }
if is_secret "$LFP" || glob_secret "$LGLOB"; then
  echo "차단됨: 시크릿 파일 접근은 금지입니다. 값이 필요하면 사용자에게 셸 환경변수로 주입해 달라고 요청하세요 (절대 규칙 F)." >&2
  exit 2
fi

[ "$TOOL" = "Edit" ] || [ "$TOOL" = "Write" ] || exit 0

# 하네스 자기보호: 훅이 없으면 Edit 한 번으로 다른 안전장치가 무력화된다
grep -qE '\.claude/(hooks/|scripts/|settings(\.local)?\.json$)|compliance/forbidden-words\.txt$' <<<"$LFP" \
  && ask "훅, 권한 설정, 문구 검사, 금지어 목록 변경입니다. 왜 필요한지 설명하고 승인받으세요."

# 이미 있는 Flyway 마이그레이션은 불변
grep -qE 'db/migration/v[0-9]+__.*\.sql$' <<<"$LFP" && [ -f "$FP" ] \
  && ask "이미 있는 마이그레이션 파일입니다. 적용됐다면 불변이니 새 버전 파일로 추가하세요."

exit 0
