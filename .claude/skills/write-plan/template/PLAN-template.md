# [PLAN-{번호}] {제목}

> 이슈: #{번호} / 브랜치: {브랜치명}
> 요구사항: {REQ-XXX-nn, ...}

## 목표
{무엇을, 왜. 1~2문장}

## 영향 범위
- 신규: `{경로}` - {역할}
- 수정: `{경로}` - {무엇을 어떻게}

## 구현 계획
> 의존 방향 순서로. 항목마다 REQ ID. 먼저 쓸 테스트가 부르는 공개 API만 시그니처까지.

1. **{계층}**: {클래스와 책임} (REQ-…)

## 결정 필요
- [ ] {미결정 사항} - 옵션 A / 옵션 B, 추천 {A} ({관련 OQ-xx})

## 검증

> 먼저 테스트 확인: 아직

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-… | 단위 | 먼저 | `backend/src/test/java/…/{Class}Test.java` | {경계 양쪽 포함} |
| REQ-… | 통합 | 나중 | `backend/src/integrationTest/java/…/{Scenario}IntegrationTest.java` | {시나리오} |

## Deviation Log
