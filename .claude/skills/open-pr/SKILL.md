---
name: open-pr
description: |
  현재 브랜치의 작업을 리뷰어 에이전트로 검토한 뒤, PR 템플릿에 맞춰 PR을 연다. 리뷰 지적을 스스로 고치지 않는다.
  Trigger: "PR 올려줘", "PR 만들어줘", "풀리퀘 열어줘"
  Do NOT use for: 커밋과 푸시(→ commit-push), 코드 수정
allowed-tools: Read, Grep, Glob, Bash, Agent
---

# PR 생성

대상 브랜치: $ARGUMENTS (비어 있으면 develop)

## 리뷰

1. 푸시되지 않은 커밋이 있으면 `commit-push`를 먼저 하라고 알리고 중단한다.
2. `git fetch origin {대상}` 후 `git log origin/{대상}..HEAD --oneline`, `git diff origin/{대상}...HEAD --stat`으로 변경 요약(이슈, 계획서, REQ, 영역별 파일)을 만든다.
   로컬 `{대상}` 브랜치는 뒤처져 있을 수 있어 기준으로 쓰지 않는다. 대상이 `develop`이 아니면 리뷰어 프롬프트에 대상 브랜치를 적는다.
3. 바뀐 파일에 해당하는 리뷰어를 병렬로 부르고 프롬프트에 변경 요약을 넣는다. 해당하는 리뷰어가 없으면 리뷰를 건너뛰고 본문의 리뷰어 판정에 `해당 없음`을 적는다.
   - 메인 코드(`backend/src/main`), `requirements.md`, `open-questions.md` → logic-reviewer
   - 프론트 코드(`frontend/`) → frontend-reviewer
   - 화면의 모양(컴포넌트, 스타일, 토큰) → design-reviewer. 목업 API로 화면을 띄워 `bash .claude/scripts/capture-screens.sh {주소} {폴더}`로 평소, 빈 날, 실패 화면을 찍고 캡처 경로를 프롬프트에 넣는다
   - 사용자 노출 문구(템플릿, 메시지, 프롬프트, 폴백, 봇 응답, `Disclaimer`, 프론트 화면 문구 `frontend/src`) → compliance-reviewer
   - 외부 입력(Webhook, 경로 변수, 봇 명령), 시크릿, client → security-reviewer
4. 판정이 `수정 필요`나 `사용자 결정 필요`면 지적을 보여주고 PR을 열지 않고 멈춘다. 문구 수준 지적은 사용자 승인 시 반영하고 재리뷰 없이 진행한다.

## 본문과 생성

1. `.github/PULL_REQUEST_TEMPLATE.md` 구조를 따른다. Summary 1~2문장, Problem과 Solution(채택 이유, 버린 대안), REQ와 상태, 실제로 확인한 Self Check만 체크.
2. 제목과 본문은 `git-convention.md` 규칙을 따른다. 확인을 기다리지 않고 만든다.
3. `gh pr create --base {대상} --title "{제목}" --body-file {파일} --assignee @me`

```
## PR 생성 완료
- **PR**: [#{번호}]({URL}) → `{base}`
- **리뷰어 판정**: {logic 통과, ...}
```
