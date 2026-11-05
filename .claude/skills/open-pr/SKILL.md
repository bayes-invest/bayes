---
name: open-pr
description: |
  현재 브랜치의 작업을 크기와 변경 영역에 맞는 리뷰어 에이전트로 검토한 뒤, PR 템플릿에 맞춰 PR을 연다. 리뷰 지적을 스스로 고치지 않는다.
  Trigger: "PR 올려줘", "PR 만들어줘", "풀리퀘 열어줘"
  Do NOT use for: 커밋과 푸시(→ commit-push), 코드 수정
allowed-tools: Read, Grep, Glob, Bash, Agent
model: sonnet
effort: medium
---

# PR 생성

대상 브랜치: $ARGUMENTS (비어 있으면 develop)

- 입력: 커밋 목록과 diff, 이슈의 크기, 계획서, `requirements.md`, 리뷰어 판정, 센서 결과
- 산출물: GitHub PR, 리뷰 판정 기록

## Phase 1: 변경 파악

1. 브랜치에서 이슈 번호를 뽑고, 이슈(크기)와 계획서(있으면)를 읽어라.
2. 푸시되지 않은 커밋이 있으면 `commit-push`를 먼저 하라고 알리고 중단한다.
3. 리뷰어에게 넘길 **변경 요약**을 한 번 만든다. 리뷰어가 각자 diff를 처음부터 다시 계산하지 않게 한다.
   ```bash
   git log develop..HEAD --oneline
   git diff develop...HEAD --stat
   ```
   요약: 크기, 계획서 경로, REQ 목록, 바뀐 파일을 영역별로 묶은 목록(domain, persistence, client, 모듈 이름, 문구, 통계, 배치, 마이그레이션, 하네스).

## Phase 2: 리뷰어 검토

1. 크기와 영역에 따라 부른다 (CLAUDE.md 작업 흐름).
   - S: logic-reviewer
   - M, L: logic-reviewer, spec-reviewer
   - 문구(템플릿, 메시지, 프롬프트, 폴백, 봇 응답, `module-notifier`, `module-summary`) → compliance-reviewer
   - 통계 모듈, 배치, `research/` → stats-reviewer
   - 외부 입력(Webhook, 경로 변수, 봇 명령), 시크릿, client → security-reviewer
2. 리뷰어 프롬프트에 변경 요약을 넣는다. 서로 의존하지 않으므로 한 번에 병렬로 부른다.
3. 리뷰어마다 판정을 기록한다: `bash harness/scripts/log-review.sh {리뷰어} "{판정}" {지적 수} {높음 수}`
   - 리뷰어는 에이전트 이름 그대로(`logic-reviewer`), 판정은 review-format 표기 그대로(`수정 필요`처럼 띄어 쓴다). 다르면 스크립트가 거부한다
4. 판정이 하나라도 `수정 필요`나 `사용자 결정 필요`면 지적 목록을 보여주고 **PR을 열지 말고** 멈춘다. 고칠지는 사용자가 정한다.
5. 심각도 `높음` 지적은 판정과 무관하게 반드시 보여준다.

> 다음 조건: 모든 판정이 `통과`이거나, 사용자가 남은 지적을 알고도 진행을 승인했을 때

## Phase 3: 센서

`harness/scripts/verify-fast.sh`와 `harness/scripts/check-spec-trace.sh --report`를 실행하고 결과를 한 줄씩 기록한다.

## Phase 4: 본문 작성

1. `.github/PULL_REQUEST_TEMPLATE.md`의 섹션 구조를 따른다.
2. 이력서와 경험 기술서의 소스가 되도록 쓴다.
   - PR Summary: 무엇을 바꿨는지 1~2문장
   - Problem: 해결하려던 문제와 원인. 여러 개면 `**문제 1 - {요약}**`
   - Solution: 채택한 방법과 이유, 버린 대안. Problem 번호와 맞춘다
   - 파일 목록을 나열하지 않는다. 수치는 측정한 값만 쓴다
3. Related Requirements: REQ마다 `- REQ-XXX-nn: {현재 상태}`. 요구사항을 바꿨으면 무엇을 왜 바꿨는지 한 줄.
4. Self Check: **실제로 확인한 항목만** 체크한다. 리뷰어 판정과 센서 결과를 한 줄씩 붙인다.
5. 제목과 본문은 `git-convention.md`의 제목 규칙과 표기 규칙을 따른다.

## Phase 5: PR 생성

1. 제목과 본문을 보여주고 확인받는다.
2. `gh pr create --base {대상} --title "{제목}" --body-file {파일} --assignee @me`
   - 리뷰어: `git-convention.md` 팀 로스터에서 호출자를 뺀 나머지. 비어 있으면 `--reviewer`를 빼고 "리뷰어 없음"으로 남긴다

## Phase 6: 결과 보고

```
## PR 생성 완료

- **PR**: [#{번호}]({URL}) → `{base}`
- **리뷰어 판정**: {부른 리뷰어만: logic 통과, spec 통과, ...}
- **센서**: verify-fast {통과/실패}, 추적 {N}/{M}
- **요구사항**: {REQ ID: 상태 목록}
```
