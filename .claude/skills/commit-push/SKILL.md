---
name: commit-push
description: |
  변경 사항을 git diff로 확인해 성격별로 묶고, 컨벤션에 맞는 커밋 메시지를 만들어 커밋, 푸시한다.
  Trigger: "커밋해줘", "커밋하고 푸시해줘", "커밋 푸시해줘", "푸시해줘", "커밋 올려줘"
  Do NOT use for: 이슈, 브랜치 생성(→ open-issue), PR 생성(→ open-pr), 코드 구현(→ implement)
allowed-tools: Bash(git *), Bash(bash .claude/scripts/*), Bash(./gradlew *), Bash(cd backend && ./gradlew *), Bash(cd frontend && npm run *), Read
---

# 커밋, 푸시

1. 브랜치에서 이슈 번호를 뽑는다. `main`, `develop`이면 중단한다.
2. `backend/gradlew`가 있으면 `cd backend && ./gradlew spotlessApply -q`. `frontend/`가 바뀌었으면 `cd frontend && npm run format && npm run lint && npm run typecheck`. 실패하면 보고하고 중단한다.
3. `bash .claude/scripts/check-compliance.sh`를 실행한다. 실패하면 원인을 보고하고 중단한다.
4. `git status --short`, `git diff`로 실제 변경을 확인하고 성격별로 묶는다. 메시지는 `.claude/spec/git-convention.md`의 `{type}: 내용(#번호)`.
   계획서와 `requirements.md` 변경은 관련 코드 커밋에 함께 넣는다.
5. 그룹별로 `git add {파일들}` → `git commit -m "{메시지}"`. 확인을 기다리지 않는다. 묶음과 메시지는 완료 보고의 표로 보인다. upstream이 `origin/{브랜치}`면 `git push`, 아니면 `git push -u origin HEAD`.

```
## 커밋, 푸시 완료
| 커밋 | 메시지 |
|------|--------|
| `{해시}` | `{type}: 내용(#번호)` |
- **다음**: `open-pr`
```
