# [PLAN-{번호}] {제목}

> 이슈: #{번호}
> 브랜치: {브랜치명}
> 크기: {M | L}
> 요구사항: {REQ-XXX-nn, ...}
> 진행: write-plan ▶ {날짜}

<!-- 진행 줄은 스킬이 끝날 때마다 갱신한다. 세션 시작 훅이 이 줄을 읽어 이어서 할 지점을 알려준다.
     예: write-plan ✔ 09-30 / write-test(먼저) ✔ / 잠금 ✔ / implement ▶ domain, persistence 완료, 다음 client -->

## 목표
{이슈에서 파악한 무엇을, 왜. 1~2문장}

## 영향 범위
### 신규 파일
- `{경로}` - {역할}

### 수정 파일
- `{경로}` - {무엇을 어떻게 바꾸는지}

## 구현 계획
> 모듈 의존 방향 순서로. 항목마다 REQ ID. "적절히 구현한다" 같은 표현 금지.
> 크기 M: 먼저 쓸 테스트가 부르는 공개 API만 시그니처까지 적고, 나머지는 클래스와 책임 한 줄로 충분하다.
> 크기 L: 클래스와 메서드 시그니처까지 적는다.

1. **domain**: {엔티티, 값 객체, 상태 enum과 전이, 포트 시그니처} (REQ-…)
2. **persistence**: {포트 구현, 쿼리 방식(JPA, QueryDSL, JDBC), 마이그레이션 파일명과 컬럼} (REQ-…)
3. **client**: {호출 API, 오류 코드 해석, 타임아웃, 한도} (REQ-…)
4. **module**: {Query/CommandService 메서드, 트랜잭션 경계, 발행과 수신 이벤트, 스케줄러} (REQ-…)
5. **app**: {포트 구현 연결, 설정값, 배치 잡과 스텝} (REQ-…)
6. **web, 렌더러**: {라우트, View record, 템플릿, 메시지 형식} (REQ-…)

해당 없는 단계는 지운다.

## 결정 필요
> 사용자와 확정해야 할 사항. 이 작업에 걸리는 열린 질문은 전부 여기로 옮긴다.
- [ ] {미결정 사항} - 옵션 A / 옵션 B, 추천 {A} ({관련 OQ-xx})

## 검증

> 먼저 테스트 잠금: 아직

<!-- 잠금 줄은 harness/scripts/lock-tests.sh만 바꾼다. 잠그면 PLAN-{번호}.lock에 경로와 해시가 남는다. -->

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-… | 단위 | 먼저 | `{모듈}/src/test/java/…/{Class}Test.java` | {경계 양쪽 포함} |
| REQ-… | 통합 | 나중 | `{모듈}/src/integrationTest/java/…/{Scenario}IntegrationTest.java` | {시나리오} |

- 리뷰어: logic-reviewer, spec-reviewer (+ {compliance / stats / security 중 해당})

## Deviation Log
> implement가 구현 중 계획을 벗어난 지점을 기록한다. 작성 시점엔 비워 둔다.
