---
name: open-issue
description: |
  작업을 구체화하고 크기(S, M/L)를 정한 뒤, 종류에 맞는 GitHub 이슈를 열고 작업 브랜치를 만들어 체크아웃한다.
  Trigger: "이슈 열어줘", "이거 작업 시작하자", "새 작업 시작하자", "기능/버그/리팩토링 이슈 만들어줘"
  Do NOT use for: 작업 계획 수립(→ write-plan), 구현(→ implement), 이미 열린 이슈에 브랜치만 파는 경우(직접 git)
---

# 작업 발의 (이슈 + 브랜치)

입력: $ARGUMENTS. '무엇을'과 '왜'까지만 다룬다. '어떻게'는 `write-plan`이 맡는다.

## 구체화

설명이 모호할 때만 묻는다. 아래를 정한다.
- **종류**: feat / fix / refactor / hotfix / docs / test / cicd / chore / analysis
- **크기**: CLAUDE.md 작업 흐름의 S 또는 M/L. 애매하면 M/L
- **제목**: `.claude/spec/git-convention.md` 제목 규칙 (40자 이내, 명사형)
- **설명** 1~3문장, **작업 항목** 체크리스트
- **관련 요구사항**: `requirements.md`의 REQ ID. 없으면 새 요구사항인지 범위 밖인지 묻는다. 막는 열린 질문(OQ)이 있으면 적는다

## 이슈와 브랜치

1. 본문은 `.github/ISSUE_TEMPLATE/{종류}-issue-template.md` 구조를 따른다 (전용 템플릿이 없으면 feat). 첫 줄 `> 크기: {S|M/L}`.
   가운데점 대신 콤마, 긴 대시 대신 짧은 대시. 본문은 스크래치 파일에 저장한다.
2. `gh issue create --title "{종류}: {제목}" --body-file {파일} --label "{라벨}" --assignee @me` (라벨은 git-convention 표)
3. 브랜치 `{종류}/{번호}-{영문-kebab-slug}`를 `origin/develop`에서 만든다 (hotfix는 base를 확인).
   ```bash
   git fetch origin develop && git checkout -b {브랜치} origin/develop && git push -u origin HEAD
   ```

```
## 발의 완료
- **이슈**: [#{번호}]({URL}) - {종류}, 크기 {S|M/L}
- **브랜치**: `{브랜치}` (base: {base})
- **요구사항**: {REQ ID 목록}, 막는 OQ {없음 또는 OQ-xx}
- **다음**: {S: 직접 수정 후 `commit-push` / M/L: `write-plan`}
```
