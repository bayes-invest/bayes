---
name: commit-push
description: |
  변경 사항을 git diff로 직접 확인해 성격별로 묶고, 컨벤션에 맞는 커밋 메시지를 만들어 사용자 확인 후 커밋, 푸시한다.
  Trigger: "커밋해줘", "커밋하고 푸시해줘", "커밋 푸시해줘", "푸시해줘", "커밋 올려줘"
  Do NOT use for: 이슈, 브랜치 생성(→ open-issue), PR 생성(→ open-pr), 코드 구현(→ implement)
allowed-tools: Bash(git *), Bash(harness/scripts/*), Bash(./gradlew *), Read
---

# 커밋, 푸시

- 입력: 작업 브랜치의 변경 사항. 계획서와 이전 스킬의 보고는 참고만 하고, 무엇이 바뀌었는지는 `git diff`로 확인한다
- 산출물: 성격별 커밋, 원격 push
- 사용자 승인 뒤의 `git add`, `git commit -m`, `git push`는 settings allow에 있다. 스킬의 도구 허용은 사용자가 답하면 풀리기 때문이다

## Phase 1: 변경 파악

1. `git branch --show-current`로 브랜치를 확인하고 이슈 번호를 뽑아라. 못 뽑으면 묻는다. 끝내 없으면 `(#번호)`를 생략한다.
2. `main`이나 `develop`이면 직접 커밋하지 않는다고 알리고 중단한다.
3. 골격 이후(`gradlew`가 있으면) `./gradlew spotlessApply -q`로 포맷을 맞춘다.
4. `harness/scripts/verify-fast.sh`를 실행하라. 실패하면 원인을 보고하고 중단한다.
5. `git status --short`, `git diff`, `git diff --staged`로 실제 변경을 확인하라. 변경이 없으면 알리고 중단한다.

## Phase 2: 커밋 그룹핑과 메시지 초안

1. `.claude/spec/git-convention.md`의 커밋 타입 표를 확인하라.
2. 변경 파일을 성격별로 묶고, 어느 파일이 어느 커밋에 들어가는지 정하라.
3. 그룹마다 `{type}: 내용(#이슈번호)`. 내용은 "무엇을 왜"를 한 줄 명사형으로.
4. `requirements.md`, 계획서, 잠금 파일(`.lock`)의 변경은 해당 기능 커밋에 함께 넣는다 (코드와 문서가 한 커밋에서 같이 바뀌어야 SSOT가 유지된다).

## Phase 3: 사용자 확인

커밋 그룹, 메시지 초안, 푸시 대상(브랜치, 첫 푸시 여부)을 보여주고 "이렇게 커밋, 푸시할까요?"로 확인받아라. 승인 전에는 커밋하지 않는다.

## Phase 4: 커밋과 푸시

1. 그룹별로 `git add {파일들}` 후 `git commit -m "{메시지}"`.
2. upstream이 `origin/{현재브랜치}`면 `git push`, 없거나 다르면 `git push -u origin HEAD`.
   ```bash
   git rev-parse --abbrev-ref --symbolic-full-name @{u} 2>/dev/null
   ```

## Phase 5: 결과 보고

```
## 커밋, 푸시 완료

| 커밋 | 메시지 |
|------|--------|
| `{짧은해시}` | `{type}: 내용(#번호)` |

- **푸시**: `{브랜치}` → `origin/{브랜치}` ({신규 upstream 설정 / 기존 추적})
- **다음**: `open-pr`
```
