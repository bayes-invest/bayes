---
name: open-issue
description: |
  작업을 대화로 구체화하고 크기(S/M/L)를 정한 뒤, 종류에 맞는 GitHub 이슈를 열고 작업 브랜치를 만들어 체크아웃한다.
  Trigger: "이슈 열어줘", "이거 작업 시작하자", "새 작업 시작하자", "기능/버그/리팩토링 이슈 만들어줘"
  Do NOT use for: 작업 계획 수립(→ write-plan), 구현(→ implement), 이미 열린 이슈에 브랜치만 파는 경우(직접 git)
allowed-tools: Read, Grep, Glob, Bash
---

# 작업 발의 (이슈 + 브랜치)

- 입력: $ARGUMENTS(작업 설명), `.claude/spec/requirements.md`, `.claude/spec/open-questions.md`, `.github/ISSUE_TEMPLATE/`
- 산출물: GitHub 이슈, 원격에 push된 작업 브랜치
- 범위: '무엇을'과 '왜'까지. '어떻게'는 `write-plan`이 맡는다.

## Phase 1: 작업 구체화 (대화)

1. $ARGUMENTS가 비었거나 모호하면 사용자와 대화로 구체화하라: 정확히 무엇을(동작, 범위, 경계), 왜(배경, 문제), 제약.
2. 아래 일곱 요소를 사용자와 확정하라.
   - **종류**: feat / fix / refactor / hotfix / docs / test / cicd / chore / analysis
   - **크기**: CLAUDE.md 작업 흐름 표의 S / M / L. 근거 한 줄과 함께 제안하고, 애매하면 큰 쪽으로
   - **제목**: 한 줄 명사형. `.claude/spec/git-convention.md` 제목 규칙 (40자 이내, 클래스명 나열과 괄호 중첩 금지)
   - **설명**: 왜 필요한지 1~3문장
   - **작업 항목**: 체크리스트
   - **연관 모듈**: 추적표 ARCH 영역의 모듈 목록에서
   - **관련 요구사항**: `requirements.md`에서 REQ ID를 찾아 제시하고 확정한다.
     - REQ가 없으면 새 요구사항인지 범위 밖인지 먼저 묻는다. 새 요구사항이면 추적표 행 추가를 작업 항목에 넣는다
     - 추적표가 비어 있으면(`sync-spec` 전) 그 사실을 알리고 REQ 없이 진행할지 묻는다
     - `open-questions.md`에서 이 작업을 막는 OQ가 있으면 적는다. 막는 OQ가 있으면 크기는 L이다
   - S 크기면 이슈 없이 바로 수정해도 되는지 사용자에게 묻는다. 이슈가 필요 없다고 하면 여기서 끝낸다.

## Phase 2: 이슈 본문 작성

1. 접두사, 라벨, 브랜치 접두사는 `git-convention.md`의 커밋 타입 표를 따른다.
2. 본문은 `.github/ISSUE_TEMPLATE/{종류}-issue-template.md` 구조를 따른다. 전용 템플릿이 없는 종류(test, cicd, chore)는 feat 템플릿을 쓴다.
   - 1. Issue Description: `> 크기: {S|M|L}` 한 줄 + 설명
   - 2. Issue Task: `- [ ] {작업명}`
   - 3. Related Module: 해당 모듈만 `- [x]`
   - 4. Related Requirements: `- REQ-XXX-nn 요구사항 한 줄`, 막는 OQ는 `- 막힘: OQ-xx`
3. 표기 규칙: 가운데점 대신 콤마, 긴 대시 대신 짧은 대시.
4. 본문은 스크래치 파일에 저장해 `--body-file`로 넘긴다.

## Phase 3: 이슈 생성

```bash
gh issue create --title "{접두}: {제목}" --body-file {본문파일} --label "{라벨}" --assignee @me
```

출력된 URL에서 이슈 번호를 파싱한다.

## Phase 4: 브랜치 생성, 체크아웃

1. 브랜치명: `{종류}/{이슈번호}-{slug}` (slug는 영문 kebab-case). 예: `feat/12-rights-issue-parser`
2. `develop`에서 분기한다. hotfix는 base를 사용자에게 확인한다.
   ```bash
   git fetch origin develop
   git checkout -b {브랜치} origin/develop    # origin/develop이 없으면 origin/main을 쓰고 보고에 적는다
   git push -u origin HEAD
   ```
   `checkout -b ... origin/develop`은 upstream을 `origin/develop`으로 잡는다. `-u origin HEAD`로 같은 이름의 원격 브랜치를 만들고 upstream을 다시 잡는다.

## Phase 5: 결과 보고

아래 형식만 채운다. base가 develop이 아니면 base 값에 드러낸다.

```
## 발의 완료

- **이슈**: [#{번호}]({URL}) - {종류}, 크기 {S|M|L} (라벨: {라벨})
- **브랜치**: `{브랜치명}` (base: {base}, 원격 push와 upstream 설정 완료)
- **요구사항**: {REQ ID 목록}, 막는 OQ {없음 또는 OQ-xx}
- **다음**: {S: 직접 수정 후 `commit-push` / M, L: `/clear` 후 `write-plan`}
```
