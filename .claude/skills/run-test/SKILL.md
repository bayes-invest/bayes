---
name: run-test
description: |
  테스트를 실행하고 실패한 테스트만 추려 원인을 분석한다. 코드는 수정하지 않는다.
  Trigger: "테스트 돌려줘", "테스트 실행해줘", "이 테스트 통과하는지 확인해줘", "테스트 결과 확인해줘", "빌드 돌려줘"
  Do NOT use for: 테스트 코드 작성(→ write-test), 빌드 설정 변경
allowed-tools: Bash(./gradlew *), Bash(harness/scripts/*), Read, Grep
model: sonnet
effort: medium
context: fork
background: false
---

<!-- 별도 컨텍스트에서 돌고 보고만 돌려준다. Gradle 로그가 메인 대화를 채우지 않게 한다 (#8).
     사용자 확인이 필요 없는 스킬이라 fork해도 흐름이 끊기지 않는다. 대화형 스킬은 fork하지 않는다. -->

# 테스트 실행

- 입력: $ARGUMENTS (비어 있음 / `integration` / 테스트 클래스나 메서드)
- 산출물: 실행 결과와 실패 원인 보고. 코드는 수정하지 않는다

## Phase 1: 실행

출력은 컨텍스트를 채운다. `--quiet`로 돌리고, 통과한 테스트의 로그는 보지 않는다.

- 비어 있으면: `./gradlew test --quiet` 후 `harness/scripts/verify-fast.sh`
- `integration`: `./gradlew integrationTest --quiet`
- 클래스나 메서드: `./gradlew test --quiet --tests "$ARGUMENTS"`

모두 통과하면 한 줄로 보고하고 끝낸다.

## Phase 2: 실패 분석

1. 실패한 `클래스#메서드`를 추출하라. 필요하면 `build/test-results/**/TEST-*.xml`에서 실패한 케이스만 읽는다.
2. 각 실패의 핵심 원인을 에러 메시지와 스택 트레이스 앞부분으로 파악하라. 필요하면 테스트 소스를 읽는다.
3. 보고: 실패 목록, 원인 요약(1~2문장), 수정 방안. 잠긴 먼저 테스트의 실패면 "메인 코드를 고칠 대상"으로 분류한다.
4. 사용자 확인 없이 코드를 수정하지 마라.
