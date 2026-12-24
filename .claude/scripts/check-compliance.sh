#!/usr/bin/env bash
# 문구 센서: 사용자 노출 문구의 금지어(허용 복합어 제외), 면책 문구 복사 여부를 검사한다.
#   check-compliance.sh              레포 전체
#   check-compliance.sh --file PATH  파일 하나
#
# 대상 (compliance.md의 paths와 맞춘다):
#   - 리소스: templates/, prompts/, fallback*.yml, messages*.properties 는 줄 전체
#   - Java: notifier, summary 패키지 메인 코드는 문자열 리터럴과 텍스트 블록만
#   - 프론트: frontend/src의 ts, tsx, js, jsx는 주석을 지운 줄 전체(문자열, JSX 텍스트), md, mdx, json은 줄 전체.
#     테스트 파일(*.test.*, *.spec.*, __tests__/)은 뺀다 (REQ-DIS-16)
# 제외: Disclaimer.java. 면책 문구는 "추천하지 않습니다"처럼 금지어를 부정문으로 담는다.
#       면책은 검사를 통과한 본문 뒤에 붙인다 (OQ-10). 면책 본문은 compliance-reviewer가 본다.
set -uo pipefail
root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"; cd "$root"
list=backend/src/main/resources/compliance/forbidden-words.txt
[[ -f $list ]] || { echo "compliance: 금지어 목록 없음 ($list)"; exit 1; }

RES_RE='(backend/src/main/resources/(templates|prompts)/|fallback[^/]*\.yml$|messages[^/]*\.properties$)'
JAVA_RE='^backend/src/main/java/bayes/module/(notifier|summary)/.*\.java$'
FRONT_RE='^frontend/src/.*\.(ts|tsx|js|jsx|md|mdx|json)$'
TEST_RE='(\.test\.|\.spec\.|/__tests__/)'

deny=(); allow=()
while IFS= read -r line || [[ -n "$line" ]]; do
  line="${line%%#*}"; line="$(echo "$line" | sed 's/[[:space:]]*$//')"
  [[ -z "$line" ]] && continue
  if [[ "$line" == !* ]]; then allow+=("${line#!}"); else deny+=("$line"); fi
done < <(tr -d '\r' < "$list")

fail=0
check_text() {   # check_text {위치} {문자열}
  local t="$2" a d
  for a in "${allow[@]}"; do t="${t//"$a"/}"; done
  for d in "${deny[@]}"; do
    [[ "$t" == *"$d"* ]] && { echo "  $1 금지어 '$d'"; fail=1; }
  done
}

scan_resource() {
  local f="$1" n=0 text
  while IFS= read -r text || [[ -n "$text" ]]; do
    n=$((n+1)); check_text "$f:$n" "$text"
  done < <(tr -d '\r' < "$f")
}

# 프론트 코드(ts, tsx, js, jsx): 주석을 지운 나머지 줄 전체를 본다. JSX 텍스트는 따옴표 밖에 있어 리터럴만 보면 놓친다.
# 빼는 주석: 줄 전체 // 주석, 한 줄 안에서 닫히는 /* */, 줄 앞에서 연 블록 주석. 줄 끝 // 주석은 검사한다(https:// 오인 방지).
# * 로 시작하는 줄도 블록 주석 안이 아니면 검사한다 (각주 같은 화면 텍스트). 줄마다 프로세스를 띄우지 않는다(속도)
scan_front() {
  local f="$1" n=0 text in_block=0 pre rest
  while IFS= read -r text || [[ -n "$text" ]]; do
    n=$((n+1))
    if (( in_block )); then
      [[ "$text" == *'*/'* ]] || continue
      in_block=0; text="${text#*\*/}"
    fi
    while [[ "$text" == *'/*'* ]]; do
      pre="${text%%/\**}"; rest="${text#*/\*}"
      [[ "$rest" == *'*/'* ]] || break
      text="$pre${rest#*\*/}"
    done
    [[ "$text" =~ ^[[:space:]]*// ]] && continue
    if [[ "$text" =~ ^[[:space:]]*\{?/\* ]]; then in_block=1; continue; fi
    check_text "$f:$n" "$text"
  done < <(tr -d '\r' < "$f")
}

# Java: 주석을 빼고 "..." 리터럴과 """ 텍스트 블록 안쪽만 본다
scan_java() {
  local f="$1" n=0 text in_block=0 lit
  while IFS= read -r text || [[ -n "$text" ]]; do
    n=$((n+1))
    if [[ $in_block -eq 1 ]]; then
      [[ "$text" == *'"""'* ]] && { in_block=0; text="${text%%\"\"\"*}"; }
      check_text "$f:$n" "$text"; continue
    fi
    [[ "$text" =~ ^[[:space:]]*(//|\*|/\*) ]] && continue
    if [[ "$text" == *'"""'* ]]; then in_block=1; continue; fi
    while IFS= read -r lit; do
      [[ -n "$lit" ]] && check_text "$f:$n" "$lit"
    done < <(grep -oE '"([^"\\]|\\.)*"' <<<"$text")
  done < <(tr -d '\r' < "$f")
}

scan() {
  local f="$1"
  [[ "$f" == */Disclaimer.java ]] && return
  if [[ "$f" =~ $JAVA_RE ]]; then scan_java "$f"
  elif [[ "$f" =~ $RES_RE ]]; then scan_resource "$f"
  elif [[ "$f" =~ $FRONT_RE ]]; then
    [[ "$f" =~ $TEST_RE ]] && return
    if [[ "$f" =~ \.(md|mdx|json)$ ]]; then scan_resource "$f"; else scan_front "$f"; fi
  fi
}

if [[ "${1:-}" == "--file" ]]; then
  [[ -f "${2:-}" ]] && scan "$2"
else
  mapfile -t files < <(git ls-files --cached --others --exclude-standard 2>/dev/null \
    | grep -E "$RES_RE|$JAVA_RE|$FRONT_RE" || true)
  for f in "${files[@]}"; do [[ -f "$f" ]] && scan "$f"; done

  # 면책 문구: Disclaimer.java의 문자열 값이 다른 메인 코드, 템플릿, 프론트 코드에 복사됐는지 (절대 규칙 B, REQ-DIS-15)
  # 프론트는 줄바꿈과 공백을 지우고 비교한다. 포매터가 긴 JSX 텍스트를 여러 줄로 나누기 때문
  disc=$(git ls-files --cached --others --exclude-standard 2>/dev/null | grep -E '/Disclaimer\.java$' | head -1)
  front=()
  for f in "${files[@]}"; do [[ "$f" =~ $FRONT_RE && ! "$f" =~ $TEST_RE && -f "$f" ]] && front+=("$f"); done
  if [[ -n "$disc" ]]; then
    while IFS= read -r lit; do
      [[ ${#lit} -lt 8 ]] && continue
      dup=$(git grep --untracked -n -F "$lit" -- 'backend/src/main/**' 2>/dev/null | grep -v '/Disclaimer\.java:' || true)
      [[ -n "$dup" ]] && { echo "  면책 문구 복사 - Disclaimer 상수를 참조하세요:"; echo "$dup" | sed 's/^/    /'; fail=1; }
      norm=$(tr -d '[:space:]' <<<"$lit")
      for f in "${front[@]}"; do
        tr -d '[:space:]' < "$f" | grep -qF -- "$norm" && { echo "  면책 문구 복사 - API 값을 쓰세요 (REQ-DIS-15): $f"; fail=1; }
      done
    done < <(grep -oE '"[^"]+"' "$disc" | tr -d '"')
  fi
fi

[[ $fail -eq 0 ]] && echo "compliance: OK" || { echo "compliance: FAIL - 금지어를 목록에서 지우지 말고 중립 표현으로 바꾼다 (compliance.md)"; exit 1; }
