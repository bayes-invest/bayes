#!/usr/bin/env bash
# 화면 캡처: 휴대폰(320, 390px)과 PC(1280px) 너비로 페이지 전체를 찍는다.
#   capture-screens.sh {HTML 파일 | http 주소} {출력 폴더}
# impeccable의 캡처 도구를 쓴다 (설치 위치는 .claude/skills/THIRD_PARTY.md)
set -euo pipefail
[[ $# -eq 2 ]] || { echo "사용법: capture-screens.sh {HTML 파일 | http 주소} {출력 폴더}"; exit 2; }
target="$1"; out="$2"
tool="$HOME/.claude/skills/impeccable/scripts/impeccable"
[[ -f "$tool" ]] || { echo "capture: impeccable이 없다 ($tool). THIRD_PARTY.md를 보고 설치한다"; exit 1; }
[[ "$target" =~ ^https?:// || -f "$target" ]] || { echo "capture: 파일이 없다 ($target)"; exit 1; }
mkdir -p "$out"
"$tool" shot "$target" --viewport 320x700,390x844,1280x900 --full --out "$out"
for w in 320x700 390x844 1280x900; do
  [[ -s "$out/$w-full.png" ]] || { echo "capture: $w 캡처 실패"; exit 1; }
done
echo "capture: OK ($out)"
