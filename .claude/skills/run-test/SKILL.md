---
name: run-test
description: |
  테스트를 실행하고 실패한 테스트만 추려 원인을 분석한다. 코드는 수정하지 않는다.
  Trigger: "테스트 돌려줘", "테스트 실행해줘", "이 테스트 통과하는지 확인해줘", "테스트 결과 확인해줘", "빌드 돌려줘"
  Do NOT use for: 테스트 코드 작성(→ write-test), 빌드 설정 변경
allowed-tools: Bash(./gradlew *), Bash(cd backend && ./gradlew *), Read, Grep
model: sonnet
context: fork
---

# 테스트 실행

대상: $ARGUMENTS (비어 있음 / `integration` / 테스트 클래스나 메서드)

1. 실행 (`--quiet`):
   - `backend/`에서 실행한다 (`cd backend && ./gradlew …`)
   - 비어 있으면 `./gradlew test --quiet`, `integration`이면 `./gradlew integrationTest --quiet`, 그 밖은 `./gradlew test --quiet --tests "$ARGUMENTS"`
2. 모두 통과하면 한 줄로 보고하고 끝낸다.
3. 실패하면 `backend/build/test-results/**/TEST-*.xml`에서 실패한 케이스만 읽어 `클래스#메서드`, 원인 1~2문장, 수정 방안을 보고한다. 먼저 쓴 테스트의 실패는 "메인 코드를 고칠 대상"으로 분류한다.
4. 코드를 수정하지 않는다.
