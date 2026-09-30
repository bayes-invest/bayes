---
name: implement
description: |
  계획서와 잠긴 먼저 테스트를 기준으로 메인 코드를 구현한다. 먼저 쓴 테스트는 수정하지 않는다.
  Trigger: "구현해줘", "계획대로 구현해", "PLAN-{번호} 구현"
  Do NOT use for: 계획 수립(→ write-plan), 테스트 작성(→ write-test), 커밋(→ commit-push)
allowed-tools: Read, Grep, Glob, Edit, Write, Bash
model: sonnet
effort: high
---

# 구현

- 입력: 계획서, 잠긴 먼저 테스트, `requirements.md`의 해당 REQ 행, `.claude/rules/`
- 산출물: 메인 코드, 계획서 Deviation Log와 진행 줄, 추적표 상태 `WIP`
- 수정 범위: 메인 코드, 마이그레이션, 설정, 계획서 Deviation Log와 진행 줄, 추적표. **먼저 쓴 테스트는 고치지 않는다**

## Phase 1: 준비

1. 계획서를 읽어라. 체크되지 않은 "결정 필요"가 있으면 멈추고 `write-plan`으로 돌려보낸다.
2. 잠금 파일(`.claude/resources/plans/PLAN-{번호}.lock`)이 있는지 확인하라. 없으면 `write-test`(먼저)와 사용자 잠금을 먼저 하라고 알리고 중단한다.
3. 잠긴 테스트를 읽어 **통과해야 할 동작**을 파악하라. 이 테스트들이 구현의 정답이다.
4. 진행 줄에 이미 끝난 단계가 있으면 거기서부터 이어서 한다.

## Phase 2: 구현

1. 모듈 의존 방향(domain → persistence → client → module → app → web) 순서로 구현하라. Deviation Log의 `뼈대:` 파일부터 채운다.
2. **먼저 쓴 테스트를 수정하지 마라.** 테스트가 틀렸다고 판단되면 critical로 멈추고, 어느 REQ의 어떤 기대값이 왜 틀렸다고 보는지 보고하라.
3. 계획과 다르게 구현한 지점은 Deviation Log에 적는다.
   - minor(이름, 파일 위치, 사소한 시그니처): 기록하고 계속
   - critical(REQ 해석, 모듈 의존, 스키마, 열린 질문 결정, 크기 초과): 기록하고 멈춰 묻는다
4. 요구사항 내용이 바뀌면 같은 작업에서 `requirements.md` 행을 고친다.
5. 명세에서 온 상수에는 `// REQ-…` 태그.
6. 모듈 하나를 끝낼 때마다 진행 줄을 갱신한다 (`implement ▶ domain, persistence 완료, 다음 client`). 세션이 끊겨도 이어갈 수 있게 한다.

## Phase 3: 확인

1. 먼저 쓴 테스트를 실행하라 (`--quiet`). 모두 통과해야 한다. 실패하면 메인 코드를 고친다.
2. `harness/scripts/verify-fast.sh`를 실행하라. `test-lock: FAIL`이면 잠긴 테스트가 바뀐 것이다. 되돌리고 보고한다.
3. 구현한 REQ 행을 `WIP`로 (`DONE`은 `write-test` 나중 모드가 바꾼다). 진행 줄을 `implement ✔`로.

## Phase 4: 결과 보고

```
## 구현 완료 - PLAN-{번호}

- **변경 파일**: 신규 {N}, 수정 {M}
- **먼저 쓴 테스트**: 통과 {N} / {전체}
- **verify-fast**: {통과 / 실패 항목}
- **요구사항**: WIP로 바꾼 REQ {목록}, 내용이 바뀐 REQ {목록 또는 "없음"}
- **Deviation**: minor {N}, critical {M} (critical로 멈췄으면 필요한 결정)
- **다음**: `write-test` (나중)
```
