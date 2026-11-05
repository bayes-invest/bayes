#!/bin/bash
# 훅과 잠금 센서 자가 테스트: 픽스처 JSON을 각 훅에 파이프해 exit code와 결정을 검증한다.
# 사용: bash .claude/hooks/test-hooks.sh
#
# expect_decision:
#   "ask"/"deny" = 해당 permissionDecision JSON이 있어야 통과
#   "none"       = 결정이 없어야 통과 (허용 케이스가 ask로 새는 것을 잡는다)
# 훅을 고치면 여기에 케이스를 추가한다.

HOOKS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
unset GITHUB_HEAD_REF   # CI(PR) 값이 테스트 임시 브랜치를 가리지 않게
REPO_DIR="$(cd "$HOOKS_DIR/../.." && pwd)"
export CLAUDE_PROJECT_DIR="${CLAUDE_PROJECT_DIR:-$REPO_DIR}"
export HARNESS_LOG_FILE; HARNESS_LOG_FILE=$(mktemp)   # 실제 결정 로그(.claude/logs)를 더럽히지 않는다
trap 'rm -f "$HARNESS_LOG_FILE"' EXIT

PASS=0
FAIL=0
ok()  { PASS=$((PASS + 1)); echo "PASS: $1"; }
bad() { FAIL=$((FAIL + 1)); echo "FAIL: $1"; }

assert_case() {
  local desc="$1" hook="$2" input="$3" expect_exit="$4" expect_decision="$5"
  local out exit_code decision
  out=$(printf '%s' "$input" | bash "$HOOKS_DIR/$hook" 2>/dev/null)
  exit_code=$?
  decision=$(printf '%s' "$out" | jq -r '.hookSpecificOutput.permissionDecision // empty' 2>/dev/null)
  local pass=1
  [ "$exit_code" = "$expect_exit" ] || pass=0
  if [ "$expect_decision" = "none" ]; then [ -z "$decision" ] || pass=0
  elif [ -n "$expect_decision" ]; then [ "$decision" = "$expect_decision" ] || pass=0
  fi
  [ "$pass" = "1" ] && ok "$desc" || bad "$desc (exit=$exit_code/$expect_exit decision=${decision:-none}/$expect_decision)"
}

bash_input()  { jq -n --arg cmd "$1" '{tool_name: "Bash", tool_input: {command: $cmd}}'; }
read_input()  { jq -n --arg p "$1" '{tool_name: "Read", tool_input: {file_path: $p}}'; }
edit_input()  { jq -n --arg p "$1" '{tool_name: "Edit", tool_input: {file_path: $p, old_string: "a", new_string: "b"}}'; }
write_input() { jq -n --arg p "$1" '{tool_name: "Write", tool_input: {file_path: $p, content: "x"}}'; }
grep_input()  { jq -n --arg p "$1" --arg g "$2" '{tool_name: "Grep", tool_input: {pattern: "KEY", path: $p, glob: $g}}'; }
winpath()     { printf '%s' "$1" | tr '/' '\\'; }

P="$CLAUDE_PROJECT_DIR"

echo "=== pre-bash: DENY ==="
assert_case "dd of=/dev/sda 차단"            pre-bash.sh "$(bash_input 'dd if=/dev/zero of=/dev/sda')" 0 deny
assert_case "포크밤 차단"                     pre-bash.sh "$(bash_input ':(){ :|:& };:')" 0 deny
assert_case "rm -rf ~ 차단"                  pre-bash.sh "$(bash_input 'rm -rf ~')" 0 deny
assert_case "rm -rf ~/ 차단"                 pre-bash.sh "$(bash_input 'rm -rf ~/')" 0 deny
assert_case "cat .env 차단"                  pre-bash.sh "$(bash_input 'cat infra/.env | grep DART')" 0 deny
assert_case "python으로 .env 읽기 차단"       pre-bash.sh "$(bash_input "python -c \"print(open('.env').read())\"")" 0 deny
assert_case "printenv 차단"                  pre-bash.sh "$(bash_input 'printenv')" 0 deny
assert_case "키 echo 차단"                   pre-bash.sh "$(bash_input 'echo $DART_API_KEY')" 0 deny
assert_case "compose config 차단"            pre-bash.sh "$(bash_input 'docker compose -f infra/docker-compose.yml config')" 0 deny

echo ""
echo "=== pre-bash: ASK ==="
assert_case "DROP  DATABASE(공백2)"          pre-bash.sh "$(bash_input 'psql -c "DROP  DATABASE bayes"')" 0 ask
assert_case "chmod -R 0777"                 pre-bash.sh "$(bash_input 'chmod -R 0777 /')" 0 ask
assert_case "rm -rf ~/하위경로는 ask"          pre-bash.sh "$(bash_input 'rm -rf ~/some/project/node_modules')" 0 ask
assert_case "flywayRepair"                  pre-bash.sh "$(bash_input './gradlew flywayRepair')" 0 ask
assert_case "마이그레이션 cp 덮어쓰기"          pre-bash.sh "$(bash_input 'cp /tmp/evil.sql persistence/src/main/resources/db/migration/V1__init.sql')" 0 ask
assert_case "refspec force push(+)"         pre-bash.sh "$(bash_input 'git push origin +main')" 0 ask
assert_case "HEAD:main 직접 푸시"             pre-bash.sh "$(bash_input 'git push origin HEAD:main')" 0 ask
assert_case "뒤에 붙은 --force"               pre-bash.sh "$(bash_input 'git push origin feat/1-x --force')" 0 ask
assert_case "훅 sed 자기수정"                 pre-bash.sh "$(bash_input 'sed -i "s/exit 2/exit 0/" .claude/hooks/pre-bash.sh')" 0 ask
assert_case "센서 덮어쓰기"                   pre-bash.sh "$(bash_input 'echo "exit 0" > harness/scripts/check-compliance.sh')" 0 ask
assert_case "잠금 파일 셸 삭제"                pre-bash.sh "$(bash_input 'rm .claude/resources/plans/PLAN-7.lock')" 0 ask
assert_case "lock-tests 잠금은 확인"           pre-bash.sh "$(bash_input 'bash harness/scripts/lock-tests.sh')" 0 ask
assert_case "lock-tests 해제는 확인"           pre-bash.sh "$(bash_input 'harness/scripts/lock-tests.sh --unlock')" 0 ask

echo ""
echo "=== pre-bash: 통과 (오탐 방지) ==="
assert_case "rg DROP TABLE 검색"             pre-bash.sh "$(bash_input 'rg "DROP TABLE" src/main/resources/db/migration/')" 0 none
assert_case "git log --grep truncate"       pre-bash.sh "$(bash_input 'git log --grep="truncate table"')" 0 none
assert_case "일반 git push"                  pre-bash.sh "$(bash_input 'git push -u origin HEAD')" 0 none
assert_case "커밋 메시지의 env 단어"           pre-bash.sh "$(bash_input 'git commit -m "fix env handling"')" 0 none
assert_case "compose --env-file 경로 지정"    pre-bash.sh "$(bash_input 'docker compose --env-file infra/.env up -d')" 0 none
assert_case "센서 실행(2>&1)"                 pre-bash.sh "$(bash_input 'harness/scripts/verify-fast.sh 2>&1 | tail -20')" 0 none
assert_case "훅 자가테스트 실행"               pre-bash.sh "$(bash_input 'bash .claude/hooks/test-hooks.sh 2>&1')" 0 none
assert_case "일반 빌드"                       pre-bash.sh "$(bash_input './gradlew build')" 0 none
assert_case ".env.example 읽기"              pre-bash.sh "$(bash_input 'cat infra/.env.example')" 0 none
assert_case "rg 결과를 임시 파일로 저장(#8 오탐)" pre-bash.sh "$(bash_input 'rg "V1__" persistence/src/main/resources/db/migration > /tmp/out.txt')" 0 none
assert_case "문서 수정 스크립트의 경로 문자열(#8 오탐)" pre-bash.sh "$(bash_input "python - <<'EOF'
print('db/migration 규칙 문서')
x = 1 > 0
EOF")" 0 none
assert_case "Notion 동기화 도구 셸 수정은 통과"  pre-bash.sh "$(bash_input 'sed -i "s/a/b/" harness/scripts/sync-notion.py')" 0 none

echo ""
echo "=== pre-bash: 읽기 전용 빠른 통과와 우회 시도 (#8) ==="
assert_case "git status 빠른 통과"            pre-bash.sh "$(bash_input 'git status')" 0 none
assert_case "git log 옵션 빠른 통과"           pre-bash.sh "$(bash_input 'git log --oneline -5')" 0 none
assert_case "ls 빠른 통과"                    pre-bash.sh "$(bash_input 'ls -la .claude')" 0 none
assert_case "git status 뒤 ; 연결은 검사"       pre-bash.sh "$(bash_input 'git status; rm -rf ~')" 0 deny
assert_case "git status 뒤 줄바꿈 연결은 검사"   pre-bash.sh "$(bash_input "git status
printenv")" 0 deny
assert_case "ls 리다이렉트로 센서 덮어쓰기는 확인" pre-bash.sh "$(bash_input 'ls > harness/scripts/check-compliance.sh')" 0 ask
assert_case "마이그레이션 sed -i는 확인"         pre-bash.sh "$(bash_input 'sed -i "s/a/b/" persistence/src/main/resources/db/migration/V1__init.sql')" 0 ask
assert_case "마이그레이션 폴더 cd 후 sed -i는 확인" pre-bash.sh "$(bash_input 'cd persistence/src/main/resources/db/migration && sed -i "s/a/b/" V1__init.sql')" 0 ask
assert_case "마이그레이션 폴더 cd 후 조회는 통과"  pre-bash.sh "$(bash_input 'cd persistence/src/main/resources/db/migration && ls')" 0 none
assert_case "마이그레이션 폴더 cd 후 2>/dev/null은 통과" pre-bash.sh "$(bash_input 'cd persistence/src/main/resources/db/migration && ls 2>/dev/null')" 0 none
assert_case "역슬래시 경로 cd 후 sed -i는 확인"   pre-bash.sh "$(bash_input 'cd persistence\src\main\resources\db\migration && sed -i "s/a/b/" V1__init.sql')" 0 ask
# 아래 셋은 rm 같은 다른 규칙 없이 git 옵션 규칙만으로 걸려야 한다
assert_case "fetch --upload-pack은 확인"       pre-bash.sh "$(bash_input "git fetch --upload-pack='sh x.sh' .")" 0 ask
assert_case "diff --output 파일 쓰기는 확인"     pre-bash.sh "$(bash_input 'git diff --output=.claude/hooks/pre-bash.sh')" 0 ask
assert_case "diff --ext-diff는 확인"           pre-bash.sh "$(bash_input 'git diff --ext-diff')" 0 ask
assert_case "diff --no-index는 확인"           pre-bash.sh "$(bash_input 'git diff --no-index /dev/null ~/.aws/credentials')" 0 ask
echo ""
echo "=== pre-file: secret ==="
assert_case ".env Read 차단"                 pre-file.sh "$(read_input "$P/infra/.env")" 0 deny
assert_case ".env.dev Read 차단"             pre-file.sh "$(read_input "$P/.env.dev")" 0 deny
assert_case "id_ed25519 Read 차단"           pre-file.sh "$(read_input "$P/keys/id_ed25519")" 0 deny
assert_case ".env.example Read 허용"         pre-file.sh "$(read_input "$P/infra/.env.example")" 0 none
assert_case "Grep path=.env 차단"            pre-file.sh "$(grep_input "$P/infra/.env" "")" 0 deny
assert_case "Grep glob=*.env* 차단"          pre-file.sh "$(grep_input "$P" "**/.env*")" 0 deny
assert_case "Grep 일반 검색 허용"              pre-file.sh "$(grep_input "$P/modules" "*.java")" 0 none
assert_case "역슬래시 .env Read 차단"          pre-file.sh "$(read_input "$(winpath "$P/infra/.env")")" 0 deny
assert_case "역슬래시 .env.example 허용"       pre-file.sh "$(read_input "$(winpath "$P/infra/.env.example")")" 0 none

echo ""
echo "=== pre-file: harness ==="
assert_case "훅 Edit 확인"                   pre-file.sh "$(edit_input "$P/.claude/hooks/pre-bash.sh")" 0 ask
assert_case "settings.json Edit 확인"        pre-file.sh "$(edit_input "$P/.claude/settings.json")" 0 ask
assert_case "센서 Edit 확인"                  pre-file.sh "$(edit_input "$P/harness/scripts/check-compliance.sh")" 0 ask
assert_case "금지어 목록 Edit 확인"             pre-file.sh "$(edit_input "$P/common/src/main/resources/compliance/forbidden-words.txt")" 0 ask
assert_case "경계 설정 Edit 확인"              pre-file.sh "$(edit_input "$P/harness/boundaries.conf")" 0 ask
assert_case "잠금 파일 Write 확인"             pre-file.sh "$(write_input "$P/.claude/resources/plans/PLAN-7.lock")" 0 ask
assert_case "역슬래시 훅 Edit 확인"            pre-file.sh "$(edit_input "$(winpath "$P/.claude/hooks/_lib.sh")")" 0 ask
assert_case "verify-fast Edit 확인"           pre-file.sh "$(edit_input "$P/harness/scripts/verify-fast.sh")" 0 ask
assert_case "lock-tests Edit 확인"            pre-file.sh "$(edit_input "$P/harness/scripts/lock-tests.sh")" 0 ask
assert_case "Notion 동기화 도구 Edit 허용(#8)"  pre-file.sh "$(edit_input "$P/harness/scripts/sync-notion.py")" 0 none
assert_case "확인 없이 실행되는 통계 도구 Edit 확인" pre-file.sh "$(edit_input "$P/harness/scripts/harness-stats.sh")" 0 ask
assert_case "확인 없이 실행되는 리뷰 기록 Edit 확인" pre-file.sh "$(edit_input "$P/harness/scripts/log-review.sh")" 0 ask
assert_case "일반 파일 Edit 허용"              pre-file.sh "$(edit_input "$P/modules/module-stats/src/main/java/com/bayes/stats/Foo.java")" 0 none
assert_case "훅 Read는 허용"                  pre-file.sh "$(read_input "$P/.claude/hooks/pre-bash.sh")" 0 none

echo ""
echo "=== settings allow와 자기보호의 일치 (#8) ==="
# 원칙: 확인 없이 실행되는 harness/scripts/ 스크립트는 반드시 자기보호 대상이다.
# allow가 와일드카드면 보호받지 않는 새 파일(check-x1.sh, check-evil.py)을 만들어 확인 없이 실행할 수 있다.
ALLOWED=$(jq -r '.permissions.allow[]' "$REPO_DIR/.claude/settings.json" | grep 'harness/scripts/')
[ -n "$ALLOWED" ] && ok "allow에 하네스 스크립트 항목이 있음" || bad "allow에 하네스 스크립트 항목이 있음"
bad_wild=$(grep -vE '^Bash\((bash )?harness/scripts/[a-z-]+\.(sh|py)( \*)?\)$' <<<"$ALLOWED")
[ -z "$bad_wild" ] && ok "allow는 정확한 파일 이름만 (뒤 인자 ' *'만 허용)" || bad "allow 와일드카드: $bad_wild"
while IFS= read -r script; do
  [ -f "$REPO_DIR/$script" ] || { bad "allow 대상 파일이 없음: $script"; continue; }
  assert_case "allow 대상 보호: $script" pre-file.sh "$(edit_input "$P/$script")" 0 ask
done < <(sed -E 's/^Bash\((bash )?([^ )]+).*/\2/' <<<"$ALLOWED" | sort -u)

echo ""
echo "=== pre-file: migration ==="
EXISTING_MIGRATION=$(git -C "$P" ls-tree -r --name-only origin/main -- persistence/src/main/resources/db/migration 2>/dev/null | grep -E 'V[0-9]+__.*\.sql' | head -1)
if [ -n "$EXISTING_MIGRATION" ]; then
  assert_case "origin/main 마이그레이션 Edit 차단"   pre-file.sh "$(edit_input "$P/$EXISTING_MIGRATION")" 0 deny
  assert_case "origin/main 마이그레이션 Write 차단"  pre-file.sh "$(write_input "$P/$EXISTING_MIGRATION")" 0 deny
  assert_case "역슬래시 기존 마이그레이션 Edit 차단"   pre-file.sh "$(edit_input "$(winpath "$P/$EXISTING_MIGRATION")")" 0 deny
  out=$(edit_input "$P/$EXISTING_MIGRATION" | (unset CLAUDE_PROJECT_DIR; bash "$HOOKS_DIR/pre-file.sh") 2>/dev/null)
  [ "$(jq -r '.hookSpecificOutput.permissionDecision // empty' <<<"$out")" = deny ] \
    && ok "CLAUDE_PROJECT_DIR 미설정 시 보수적 차단" || bad "CLAUDE_PROJECT_DIR 미설정 시 보수적 차단"
else
  echo "SKIP: origin/main 마이그레이션이 없어 기존 파일 케이스 생략"
fi
assert_case "신규 V파일 Edit 허용"   pre-file.sh "$(edit_input "$P/persistence/src/main/resources/db/migration/V9999__never_exists.sql")" 0 none
assert_case "신규 V파일 Write 허용"  pre-file.sh "$(write_input "$P/persistence/src/main/resources/db/migration/V9999__never_exists.sql")" 0 none

echo ""
echo "=== 테스트 잠금: pre-file, pre-bash, lock-tests, check-test-lock ==="
TF=$(mktemp -d)
(
  cd "$TF" && { git init -q -b feat/77-sample 2>/dev/null || { git init -q && git checkout -q -b feat/77-sample; }; }
  mkdir -p .claude/resources/plans modules/module-stats/src/test/java/x harness/scripts
  cp "$REPO_DIR/harness/scripts/lock-tests.sh" "$REPO_DIR/harness/scripts/check-test-lock.sh" harness/scripts/
  echo 'class D0ResolverTest {}' > modules/module-stats/src/test/java/x/D0ResolverTest.java
  cat > .claude/resources/plans/PLAN-77.md <<'PLAN'
# [PLAN-77] 예시

## 검증

> 먼저 테스트 잠금: 아직

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-08 | 단위 | 먼저 | `modules/module-stats/src/test/java/x/D0ResolverTest.java` | 15:29 / 15:30 |
| REQ-STAT-11 | 배치 | 나중 | `apps/app-batch/src/integrationTest/java/x/EventReturnJobTest.java` | 재실행 |

## Deviation Log
PLAN
)
TEST_FILE="$TF/modules/module-stats/src/test/java/x/D0ResolverTest.java"
PLAN_FILE="$TF/.claude/resources/plans/PLAN-77.md"
TF_RUN() { CLAUDE_PROJECT_DIR="$TF" assert_case "$@"; }

TF_RUN "잠금 전 먼저 테스트 Edit 통과"    pre-file.sh "$(edit_input "$TEST_FILE")" 0 none
( cd "$TF" && bash harness/scripts/lock-tests.sh >/dev/null ) && [ -f "$TF/.claude/resources/plans/PLAN-77.lock" ] \
  && ok "lock-tests.sh가 잠금 파일 생성" || bad "lock-tests.sh가 잠금 파일 생성"
grep -qE '먼저 테스트 잠금: [0-9]{4}-' "$PLAN_FILE" && ok "계획서 잠금 줄 날짜로 갱신" || bad "계획서 잠금 줄 날짜로 갱신"
( cd "$TF" && bash harness/scripts/check-test-lock.sh >/dev/null ) && ok "잠금 직후 센서 통과" || bad "잠금 직후 센서 통과"

TF_RUN "잠긴 먼저 테스트 Edit 확인"        pre-file.sh "$(edit_input "$TEST_FILE")" 0 ask
TF_RUN "역슬래시 잠긴 테스트 Edit 확인"     pre-file.sh "$(edit_input "$(winpath "$TEST_FILE")")" 0 ask
TF_RUN "잠긴 테스트 sed -i 확인"           pre-bash.sh "$(bash_input 'sed -i "s/a/b/" modules/module-stats/src/test/java/x/D0ResolverTest.java')" 0 ask
TF_RUN "잠긴 테스트 git checkout 확인"     pre-bash.sh "$(bash_input 'git checkout -- modules/module-stats/src/test/java/x/D0ResolverTest.java')" 0 ask
TF_RUN "나중 테스트 Edit 통과"             pre-file.sh "$(edit_input "$TF/apps/app-batch/src/integrationTest/java/x/EventReturnJobTest.java")" 0 none
TF_RUN "메인 코드 Edit 통과"               pre-file.sh "$(edit_input "$TF/modules/module-stats/src/main/java/x/D0Resolver.java")" 0 none
lockedit=$(jq -n --arg p "$PLAN_FILE" '{tool_name:"Edit",tool_input:{file_path:$p, old_string:"> 먼저 테스트 잠금: 2026-09-23", new_string:"> 먼저 테스트 잠금: 아직"}}')
TF_RUN "잠금 줄 직접 편집 확인"             pre-file.sh "$lockedit" 0 ask
tableedit=$(jq -n --arg p "$PLAN_FILE" '{tool_name:"Edit",tool_input:{file_path:$p, old_string:"| 단위 | 먼저 |", new_string:"| 단위 | 나중 |"}}')
TF_RUN "표에서 먼저→나중 편집은 통과하지만"   pre-file.sh "$tableedit" 0 none
sed -i 's/| 단위 | 먼저 |/| 단위 | 나중 |/' "$PLAN_FILE"
TF_RUN "...보호는 잠금 파일 기준이라 유지"    pre-file.sh "$(edit_input "$TEST_FILE")" 0 ask

echo 'class D0ResolverTest { /* changed */ }' > "$TEST_FILE"
( cd "$TF" && bash harness/scripts/check-test-lock.sh >/dev/null ) && bad "우회 변경을 센서가 잡음" || ok "우회 변경을 센서가 잡음"
rm -rf "$TF"

echo ""
echo "=== post-edit, stop-verify ==="
PE=$(mktemp -d)
(
  cd "$PE" && git init -q && mkdir -p harness/scripts common/src/main/resources/compliance \
    modules/module-notifier/src/main/java/x modules/module-web/src/main/resources/templates
  cp "$REPO_DIR/harness/scripts/check-compliance.sh" harness/scripts/
  printf '매수\n추천\n!공개매수\n' > common/src/main/resources/compliance/forbidden-words.txt
  printf 'class M {\n  // 매수 권유 금지 주석은 검사하지 않는다\n  String ok = "공개매수 공시";\n  String bad = "지금 매수";\n}\n' \
    > modules/module-notifier/src/main/java/x/M.java
  printf 'class Disclaimer { String T = "종목을 추천하지 않습니다"; }\n' > modules/module-notifier/src/main/java/x/Disclaimer.java
  printf '<p th:text="${summary}">요약</p>\n' > modules/module-web/src/main/resources/templates/a.html
)
pe() { printf '%s' "$(write_input "$PE/$1")" | CLAUDE_PROJECT_DIR="$PE" bash "$HOOKS_DIR/post-edit.sh" 2>/dev/null; }
out=$(pe modules/module-notifier/src/main/java/x/M.java)
jq -e '.hookSpecificOutput.additionalContext | test("M.java:4 금지어 .매수.")' <<<"$out" >/dev/null 2>&1 \
  && ok "Java 리터럴 금지어를 편집 직후 알림 (4번째 줄만)" || bad "Java 리터럴 금지어를 편집 직후 알림: $out"
grep -q 'M.java:2\|M.java:3' <<<"$out" && bad "주석과 허용 복합어는 무시" || ok "주석과 허용 복합어는 무시"
[ -z "$(pe modules/module-notifier/src/main/java/x/Disclaimer.java)" ] && ok "Disclaimer.java는 검사 제외" || bad "Disclaimer.java는 검사 제외"
[ -z "$(pe modules/module-web/src/main/resources/templates/a.html)" ] && ok "문제없는 템플릿은 출력 없음" || bad "문제없는 템플릿은 출력 없음"
[ -s "$PE/.claude/logs/.turn-dirty" ] && ok "편집 표시 기록" || bad "편집 표시 기록"
out=$(echo '{"stop_hook_active":false}' | CLAUDE_PROJECT_DIR="$PE" bash "$HOOKS_DIR/stop-verify.sh" 2>/dev/null)
[ -z "$out" ] && [ ! -f "$PE/.claude/logs/.turn-dirty" ] && ok "verify-fast 없으면 통과하고 표시 삭제" || bad "verify-fast 없으면 통과하고 표시 삭제"
out=$(echo '{"stop_hook_active":false}' | CLAUDE_PROJECT_DIR="$PE" bash "$HOOKS_DIR/stop-verify.sh" 2>/dev/null)
[ -z "$out" ] && ok "편집 없는 턴은 Stop 검사 생략" || bad "편집 없는 턴은 Stop 검사 생략"
grep -q $'\tcontext\tcompliance\t' "$HARNESS_LOG_FILE" 2>/dev/null && ok "결정 로그 기록" || bad "결정 로그 기록"
rm -rf "$PE"

echo ""
echo "=== 센서 표 파싱, 리뷰 기록 검증 (#8) ==="
SN=$(mktemp -d)
(
  cd "$SN" && git init -q && mkdir -p .claude/spec harness/scripts modules/module-stats/src/test/java/x modules/module-stats/src/main/java/x
  cp "$REPO_DIR/harness/scripts/check-spec-trace.sh" "$REPO_DIR/harness/scripts/check-doc-code.sh" \
     "$REPO_DIR/harness/scripts/log-review.sh" harness/scripts/
  printf '%s\r\n' '| ID | 요구사항 | 출처 | 검증 | 상태 |' '|---|---|---|---|---|' \
    '|  REQ-ABC-01  | 태그 있음 | 명세 |  단위  |  DONE  |' \
    '| REQ-ABC-02 | 태그 없음 | 명세 | 단위 | DONE |' \
    '| REQ-ABC-03 | 수동 검증 | 명세 | 수동 | DONE |' \
    '| REQ-ABC-04 | 폐기됨 | 명세 | 단위 | 폐기 |' > .claude/spec/requirements.md
  echo '@Tag("REQ-ABC-01") class ATest {}' > modules/module-stats/src/test/java/x/ATest.java
)
out=$(cd "$SN" && bash harness/scripts/check-spec-trace.sh 2>&1); rc=$?
[ $rc -ne 0 ] && grep -q 'REQ-ABC-02' <<<"$out" && ! grep -q 'REQ-ABC-0[134]:' <<<"$out" \
  && ok "spec-trace: DONE 단위 REQ의 태그 누락만 실패 (공백, CRLF 처리)" || bad "spec-trace 파싱: $out"
grep -q '1 / 3' <<<"$out" && ok "spec-trace: 폐기 제외 집계" || bad "spec-trace 집계: $out"
echo 'class B { /* REQ-ABC-04 */ }' > "$SN/modules/module-stats/src/main/java/x/B.java"
out=$(cd "$SN" && bash harness/scripts/check-doc-code.sh 2>&1)
grep -q 'B.java:1: REQ-ABC-04 는 폐기된' <<<"$out" && ok "doc-code: 폐기 REQ 참조를 파일:줄로 보고" || bad "doc-code 폐기: $out"
echo 'class B { /* REQ-ZZZ-99 */ }' > "$SN/modules/module-stats/src/main/java/x/B.java"
out=$(cd "$SN" && bash harness/scripts/check-doc-code.sh 2>&1)
grep -q 'REQ-ZZZ-99 는 추적표에 없습니다' <<<"$out" && ok "doc-code: 추적표에 없는 REQ 실패" || bad "doc-code 없음: $out"
rm "$SN/modules/module-stats/src/test/java/x/ATest.java"
out=$(cd "$SN" && bash harness/scripts/check-doc-code.sh 2>&1)
grep -q 'B.java:1: REQ-ZZZ-99' <<<"$out" && ok "doc-code: 파일이 하나여도 위치에 파일명 표시" || bad "doc-code 단일 파일: $out"
( cd "$SN" && bash harness/scripts/log-review.sh logic 통과 1 0 >/dev/null ) && bad "log-review: 축약 이름 거부" || ok "log-review: 축약 이름 거부"
( cd "$SN" && bash harness/scripts/log-review.sh logic-reviewer 수정필요 1 0 >/dev/null ) && bad "log-review: 붙여 쓴 판정 거부" || ok "log-review: 붙여 쓴 판정 거부"
( cd "$SN" && bash harness/scripts/log-review.sh logic-reviewer "수정 필요" 2 1 >/dev/null ) \
  && grep -q $'\topen-pr\t수정 필요\tlogic-reviewer\t지적 2, 높음 1' "$SN/.claude/logs/harness.tsv" \
  && ok "log-review: 올바른 값은 기록" || bad "log-review: 올바른 값은 기록"
rm -rf "$SN"

echo ""
[ ! -f "$REPO_DIR/.claude/logs/harness.tsv" ] || ! grep -q 'never_exists\|PLAN-7.lock' "$REPO_DIR/.claude/logs/harness.tsv" \
  && ok "자가 테스트가 실제 결정 로그를 더럽히지 않음" || bad "자가 테스트가 실제 결정 로그를 더럽히지 않음"

echo ""
echo "결과: PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ]
