#!/bin/bash
# PreToolUse(Bash): 위험한 명령과 시크릿 노출 차단
#   DENY : 되돌릴 수 없는 명령, 시크릿 노출 -> stderr 사유 + exit 2
#   ASK  : 정당한 사용도 있지만 확인이 필요한 명령 -> permissionDecision "ask"
# settings.json deny와 겹치는 패턴은 넣지 않는다. 패턴을 끝없이 늘리지 않는다.

command -v jq >/dev/null 2>&1 || { echo "차단됨: jq가 없어 안전 검사를 수행할 수 없습니다." >&2; exit 2; }

CMD=$(jq -r '.tool_input.command // empty')
[ -z "$CMD" ] && exit 0

deny() { echo "차단됨: $1" >&2; exit 2; }
ask() {
  jq -n --arg r "$1" '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "ask", permissionDecisionReason: $r}}'
  exit 0
}

# 소문자, 슬래시 경로, 공백 하나로 정규화한 사본에 검사한다 (.ENV, .claude\hooks 같은 우회 차단)
NORM=$(printf '%s' "$CMD" | tr '[:upper:]' '[:lower:]' | tr '\\' '/' | tr -s '[:space:]' ' ')
has() { grep -qE "$1" <<<"$NORM"; }

# ── DENY: 파괴적 명령 ──
grep -qF ':(){ :|:& };:' <<<"$NORM" && deny "포크밤으로 의심되는 명령입니다."
has '(>|of=) *\/dev\/(sd[a-z]|nvme|r?disk)' && deny "디스크 디바이스에 직접 쓰는 명령입니다."
has 'mkfs(\.| )' && deny "파일시스템을 새로 만드는 명령입니다."
has 'rm +-[a-z]*r[a-z]* +(-[a-z]+ +)*(/|~/?|\$home/?)(\*|[[:space:]]|$)' && deny "루트나 홈 디렉터리를 재귀 삭제하는 명령입니다."

# ── DENY: 시크릿 노출 (절대 규칙 F) ──
SECRET="값이 필요하면 사용자에게 셸 환경변수로 주입해 달라고 요청하세요 (절대 규칙 F)."
STRIPPED=$(sed 's/\.env\.example//g' <<<"$NORM")
grep -qE '(cat|less|more|head|tail|bat|grep|rg|source|cp|mv|scp|base64|xxd|od|sed|awk|jq|cut|diff|sort|nl|type|strings|python[0-9]*|node)[[:space:]].*\.env([[:space:]]|$|\.|"|'"'"')' <<<"$STRIPPED" \
  && deny ".env 파일을 읽거나 옮기는 명령입니다. $SECRET"
has '(^|[;&|] *)(printenv|env|set|export -p) *($|[;&|])' && deny "환경변수 전체 출력입니다. $SECRET"
grep -qE '(echo|printf)[[:space:]].*\$\{?(DART|KIS|TELEGRAM|ADMIN_BOT|LLM|ANTHROPIC|OPENAI|DB|DATA_GO_KR|KRX)_' <<<"$CMD" && deny "시크릿 환경변수 출력입니다. $SECRET"
has 'docker( |-)compose .*config( |$)|docker inspect' && deny "compose config, docker inspect는 주입된 시크릿을 출력합니다. $SECRET"

# ── ASK ──
if has '(psql|mysql|mariadb|docker exec)'; then
  has 'drop +(database|table|schema)|truncate table' && ask "DB 클라이언트에서 DROP/TRUNCATE가 감지되었습니다."
fi
has 'chmod' && has '777' && ask "권한을 777로 바꾸는 명령입니다."
has 'rm +-[a-z]*r[a-z]*( |$)|rm +--recursive' && ask "재귀 삭제(rm -r 계열) 명령입니다. 대상 경로를 확인하세요."
has 'find .*-delete|xargs .*rm' && ask "find/xargs를 통한 일괄 삭제 명령입니다."
has 'git push .*[[:space:]]\+[a-z0-9]|git push .*:(main|develop)( |$)' && ask "force push 또는 main/develop 직접 푸시로 보입니다."
has 'git clean' && ask "git clean은 추적되지 않는 파일을 지웁니다."
has 'flyway ?(clean|repair)' && ask "Flyway 파괴적 태스크(clean/repair)입니다."
# allow의 git diff*, log*, show*, fetch*가 이 옵션까지 확인 없이 실행한다. git은 긴 옵션의 앞부분만 받아 준다
#   --output: 파일 쓰기 / --upload-pack: 셸 명령 실행 / --ext-diff: 외부 명령 / --no-index: 저장소 밖 파일 읽기
has '(^|[;&|[:space:]])git( +[^;&|]*)? +--(ou|upl|ext|no-i)' && ask "파일 쓰기, 외부 명령, 저장소 밖 읽기 git 옵션입니다."

WRITE_OPS='(sed +-i|tee|>>?|mv |cp |rm |chmod |git (mv|rm|checkout|restore) )'
writes_to() { grep -qE "${WRITE_OPS}[^|;&]*($1)" <<<"$NORM"; }
writes_to 'db/migration' && ask "적용된 마이그레이션은 불변입니다. 새 버전 파일로 추가하세요."
writes_to '\.claude/(hooks|settings|scripts)|forbidden-words\.txt' && ask "훅, 권한 설정, 문구 검사, 금지어 목록을 바꾸는 명령입니다. 사용자 승인이 필요합니다."

exit 0
