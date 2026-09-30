#!/bin/bash
# SessionStart(startup|resume|clear|compact): 이어서 작업할 지점을 5줄 안으로 알려준다 (G5).
# 작업 흐름은 여러 세션에 걸친다. 인계의 원본은 계획서이고, 이 훅은 그 위치와 진행 줄만 가리킨다.
# stdout은 컨텍스트에 들어간다. 이슈 브랜치가 아니면 아무것도 출력하지 않는다.

source "$(dirname "${BASH_SOURCE[0]}")/_lib.sh" 2>/dev/null || exit 0
cd "${CLAUDE_PROJECT_DIR:-.}" 2>/dev/null || exit 0

BRANCH=$(git branch --show-current 2>/dev/null)
ISSUE=$(current_issue)
[ -z "$ISSUE" ] && exit 0
PLAN=$(plan_path "$ISSUE")
LOCK=$(lock_path "$ISSUE")

echo "[Bayes] 브랜치 $BRANCH (이슈 #$ISSUE)"
if [ -f "$PLAN" ]; then
  tr -d '\r' < "$PLAN" | grep -m1 -E '^> 크기:' | sed 's/^> /[Bayes] /'
  tr -d '\r' < "$PLAN" | grep -m1 -E '^> 진행:' | sed 's/^> /[Bayes] /'
  if [ -f "$LOCK" ]; then
    echo "[Bayes] 먼저 테스트 잠김 ($(grep -cvE '^#|^$' "$LOCK")개). 구현을 테스트에 맞춘다"
  else
    echo "[Bayes] 먼저 테스트 잠금 전"
  fi
  OPEN=$(tr -d '\r' < "$PLAN" | grep -cE '^- \[ \]')
  [ "$OPEN" -gt 0 ] && echo "[Bayes] 계획서에 체크 안 된 결정 필요 $OPEN개. 구현 전에 사용자와 확정한다"
  echo "[Bayes] 계획서: $PLAN"
else
  echo "[Bayes] 계획서 없음. 크기 M, L이면 write-plan부터"
fi
exit 0
