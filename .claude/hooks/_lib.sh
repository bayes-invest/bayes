#!/bin/bash
# 훅 공통 함수. 각 훅이 source한다.
# Windows(Git Bash)에서 Claude Code는 file_path를 역슬래시로 넘긴다 (C:\Users\...\bayes\.env).
# 슬래시로 비교하는 검사는 역슬래시 경로에 절대 걸리지 않으므로, 비교 전에 반드시 정규화한다.

# 경로 정규화: 역슬래시 → 슬래시, Git Bash면 C:/... 형식으로 통일
norm_path() {
  local p="${1//\\//}"
  if command -v cygpath >/dev/null 2>&1; then
    p=$(cygpath -m "$p" 2>/dev/null || printf '%s' "$p")
  fi
  printf '%s' "$p"
}

# 프로젝트 기준 상대 경로 (Windows는 대소문자 무시)
rel_path() {
  local file root
  file=$(norm_path "$1"); root=$(norm_path "${CLAUDE_PROJECT_DIR:-$(pwd)}")
  root="${root%/}"
  if command -v cygpath >/dev/null 2>&1; then
    local lf="${file,,}" lr="${root,,}"
    [[ "$lf" == "$lr/"* ]] && { printf '%s' "${file:${#root}+1}"; return; }
  else
    [[ "$file" == "$root/"* ]] && { printf '%s' "${file#"$root"/}"; return; }
  fi
  printf '%s' "$file"
}

# 하네스 결정 기록 (G6). 어떤 장치가 실제로 무엇을 막았는지 나중에 세기 위해 남긴다.
# 형식: 날짜 \t 훅 \t 결정(deny|ask|block|context) \t 검사 이름 \t 대상
# 파일은 .gitignore 대상이다. 기록 실패는 훅 동작에 영향을 주지 않는다.
# HARNESS_LOG_FILE이 있으면 그 파일에 쓴다 (test-hooks.sh가 실제 기록을 더럽히지 않게).
log_decision() {
  local file="${HARNESS_LOG_FILE:-${CLAUDE_PROJECT_DIR:-.}/.claude/logs/harness.tsv}"
  mkdir -p "$(dirname "$file")" 2>/dev/null || return 0
  printf '%s\t%s\t%s\t%s\t%s\n' "$(date +%F)" "${HOOK_NAME:-$(basename "$0")}" "$1" "$2" "${3//$'\n'/ }" \
    >> "$file" 2>/dev/null || true
}

# PreToolUse 결정 출력. decide {deny|ask} {검사 이름} {대상} {사유}
decide() {
  log_decision "$1" "$2" "$3"
  jq -n --arg d "$1" --arg r "$4" \
    '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: $d, permissionDecisionReason: $r}}'
  exit 0
}

# 현재 브랜치의 이슈 번호와 계획서, 잠금 파일
# 브랜치: {type}/{번호}-{slug}. CI(PR)에서는 GITHUB_HEAD_REF를 쓴다.
current_issue() {
  local b="${GITHUB_HEAD_REF:-$(git -C "${CLAUDE_PROJECT_DIR:-.}" branch --show-current 2>/dev/null)}"
  printf '%s' "$b" | sed -nE 's#^[a-z]+/([0-9]+)-.*#\1#p'
}
plan_path() { printf '.claude/resources/plans/PLAN-%s.md' "$1"; }
lock_path() { printf '.claude/resources/plans/PLAN-%s.lock' "$1"; }

# 잠긴 테스트 경로 목록 (한 줄에 하나). 잠금 파일이 없으면 빈 출력.
locked_tests() {
  local lock="${CLAUDE_PROJECT_DIR:-.}/$(lock_path "$1")"
  [ -f "$lock" ] || return 0
  tr -d '\r' < "$lock" | awk -F'\t' '!/^#/ && NF>=2 {print $1}'
}
