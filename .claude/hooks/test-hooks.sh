#!/bin/bash
# 훅 자가 테스트: bash .claude/hooks/test-hooks.sh
# 기대 결과: deny(exit 2), ask(JSON), allow(출력 없음, exit 0)
cd "$(dirname "$0")" || exit 1
fail=0

run() {   # run {훅} {기대 deny|ask|allow} {입력 JSON}
  local out rc got
  out=$(printf '%s' "$3" | bash "$1" 2>/dev/null); rc=$?
  if [ $rc -eq 2 ]; then got=deny
  elif grep -q '"ask"' <<<"$out"; then got=ask
  else got=allow; fi
  if [ "$got" != "$2" ]; then echo "FAIL $1 기대 $2, 실제 $got: $3"; fail=1; fi
}
bash_cmd() { jq -nc --arg c "$1" '{tool_input: {command: $c}}'; }
file_op() { jq -nc --arg t "$1" --arg p "$2" '{tool_name: $t, tool_input: {file_path: $p}}'; }
grep_op() { jq -nc --arg p "$1" --arg g "$2" '{tool_name: "Grep", tool_input: {path: $p, glob: $g}}'; }

B=block-dangerous-commands.sh
run $B deny  "$(bash_cmd 'rm -rf /')"
run $B deny  "$(bash_cmd 'cat .env')"
run $B deny  "$(bash_cmd 'cat .ENV')"
run $B deny  "$(bash_cmd 'xxd .env')"
run $B deny  "$(bash_cmd 'od -c .env.staging')"
run $B deny  "$(bash_cmd 'printenv')"
run $B deny  "$(bash_cmd 'echo $DART_API_KEY')"
run $B deny  "$(bash_cmd 'echo $DATA_GO_KR_API_KEY')"
run $B deny  "$(bash_cmd 'echo $KRX_API_KEY')"
run $B allow "$(bash_cmd 'cat backend/.env.example')"
run $B deny  "$(bash_cmd 'git diff --no-index /dev/null .env')"
run $B ask   "$(bash_cmd 'git diff --no-index /tmp/a /tmp/b')"
run $B ask   "$(bash_cmd 'git diff --output=.claude/hooks/x.sh HEAD~1')"
run $B ask   "$(bash_cmd 'git fetch --upload-pack="touch x"')"
run $B ask   "$(bash_cmd 'rm -r build')"
run $B ask   "$(bash_cmd 'git push origin HEAD:main')"
run $B ask   "$(bash_cmd 'sed -i s/a/b/ .claude/hooks/protect-files.sh')"
run $B ask   "$(bash_cmd 'sed -i s/a/b/ .claude\hooks\protect-files.sh')"
run $B ask   "$(bash_cmd 'mv x backend/src/main/resources/db/migration/V1__init.sql')"
run $B allow "$(bash_cmd './gradlew test')"
run $B allow "$(bash_cmd 'cd backend && ./gradlew test')"
run $B allow "$(bash_cmd 'git status')"
run $B allow "$(bash_cmd 'git diff --stat')"

P=protect-files.sh
run $P deny  "$(file_op Read 'C:\repo\.env')"
run $P deny  "$(file_op Read 'C:\x\.ENV')"
run $P deny  "$(file_op Read '/repo/.env.staging')"
run $P deny  "$(file_op Read '/repo/secrets/dart.key')"
run $P deny  "$(grep_op '/repo/secrets' '')"
run $P deny  "$(grep_op '/repo' '**/.env*')"
run $P allow "$(grep_op '/repo/src' '*.java')"
run $P allow "$(file_op Read '/repo/backend/.env.example')"
run $P ask   "$(file_op Edit 'C:\repo\.claude\settings.json')"
run $P ask   "$(file_op Write '/repo/.claude/hooks/x.sh')"
run $P ask   "$(file_op Edit '/x/.claude/Hooks/a.sh')"
run $P ask   "$(file_op Edit '/repo/backend/src/main/resources/compliance/forbidden-words.txt')"
run $P allow "$(file_op Read '/repo/.claude/hooks/x.sh')"
run $P allow "$(file_op Edit '/repo/backend/src/main/java/A.java')"

[ $fail -eq 0 ] && echo "test-hooks: OK" || { echo "test-hooks: FAIL"; exit 1; }
