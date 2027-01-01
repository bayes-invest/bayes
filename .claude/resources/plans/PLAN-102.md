# [PLAN-102] 상세 화면에 잠깐의 실패가 오래 남는 문제 수정

> 이슈: #102 / 브랜치: fix/102-detail-cache
> 요구사항: REQ-WEB-04, REQ-WEB-17, REQ-WEB-22, REQ-WEB-29

## 목표
통계 조회가 한 번 실패했거나 원문을 읽는 중일 때 만든 상세 응답을 캐시하지 않는다. 다음 방문자는 통계가 돌아오거나 원문을 다 읽은 즉시 제대로 된 화면을 본다.

## 지금 상태에서 확인한 것
- 백엔드는 상태와 상관없이 `max-age=300, public`을 준다(`DisclosureApiController`)
- 프론트는 `revalidate: 300`으로 부른다(`load-disclosure-detail.ts`). Next.js 16.5.3은 백엔드의 `Cache-Control`을 보지 않고 200 응답을 저장한다(`patch-fetch.js`). 그래서 백엔드만 고치면 고쳐지지 않는다
- 5분이 지나도 첫 방문자에게는 저장된 응답을 그대로 주고 뒤에서 새로 받는다. 방문이 뜸하면 실패 화면이 몇 시간 뒤에도 한 번 더 보인다
- 저장된 응답에는 백엔드의 헤더도 함께 남아, 프론트가 꺼낸 뒤에 잠깐의 상태였는지 알 수 있다
- "원문을 읽는 중"은 처리 단계 `COLLECTED`다. 다 읽으면 `CLASSIFIED`, 끝내 못 읽으면 `FAILED`, 과거 공시는 `BACKFILLED`라 섞이지 않는다
- 원문을 받지 못하면 5분마다 최대 3번 다시 시도한다(REQ-BASE-47, `Disclosure.MAX_RETRIES`). 읽는 중인 상태가 20분쯤 이어질 수 있다
- 404와 500 응답은 지금도 저장하지 않는다

## 영향 범위
- 신규: `backend/src/main/java/bayes/module/web/service/DetailCacheRule.java` - 응답이 굳은 상태인지 판정
- 신규: `backend/src/main/java/bayes/module/web/dto/DisclosureDetailResult.java` - 화면 값과 굳은 상태 여부. 여부는 JSON에 싣지 않는다
- 수정: `backend/src/main/java/bayes/module/web/service/DisclosureDetailQueryService.java` - 판정 결과를 함께 돌려준다
- 수정: `backend/src/main/java/bayes/module/web/DisclosureApiController.java` - 상태에 따라 캐시 헤더를 나눈다
- 수정: `frontend/src/lib/disclosure-detail.ts`, `load-disclosure-detail.ts` - 저장된 응답이 잠깐의 상태면 다시 부른다
- 수정: `frontend/src/mocks/server.ts` - 통계 실패와 읽는 중 목업에 같은 헤더를 준다
- 수정: `requirements.md` - REQ-WEB-04, REQ-WEB-17, REQ-WEB-22에 예외를 적는다
- 수정: `docs/adr/0009-nextjs-frontend.md` - `icn1` 확인 결과(#106에서 확인)

## 구현 계획
> 의존 방향 순서로.

1. **module/web/service**: `DetailCacheRule.isSettled(ProcessingStage stage, DetailStats stats)`. 통계를 읽지 못했거나(`stats`가 null) 단계가 `COLLECTED`면 false, 그 밖은 true (REQ-WEB-22)
2. **module/web**: 굳은 상태는 지금처럼 5분, 아니면 `no-store`를 준다 (REQ-WEB-17, REQ-WEB-22)
3. **frontend/lib**: `loadDisclosureDetail(rceptNo)`는 지금처럼 5분 캐시로 부르고, 응답 헤더가 잠깐의 상태면 캐시를 거치지 않고 한 번 더 부른다. 두 번째 호출이 실패하면 첫 응답을 쓴다. 공시는 보이는데 실패 화면으로 바뀌지 않게 하기 위해서다 (REQ-WEB-04, REQ-WEB-29)
4. **mocks**: `MOCK_DETAIL=error`와 읽는 중 상태에 백엔드와 같은 헤더 (REQ-WEB-35)
5. **문서**: 추적표와 ADR-0009

범위 밖
- 화면의 모양과 문구(D3)
- 목록 `/`의 캐시(30초)와 404 화면
- 정상 응답이 5분 뒤 첫 방문자에게 한 번 더 보이는 것. 바뀌는 값이 하루 한 번 집계하는 통계뿐이다

## 결정 필요
- [x] **D1. 잠깐의 상태를 얼마나 캐시할지** - A. 캐시하지 않음(`no-store`) (2027-01-01). 새로고침하면 바로 회복된다. 대신 통계 저장소가 멈춘 동안 방문마다 백엔드를 부른다
- [x] **D2. 프론트가 따르게 하는 방법** - A. 5분 캐시를 두고 잠깐의 상태일 때만 다시 부름 (2027-01-01). 프론트 캐시를 없애면 방문마다 백엔드를 부르고, `use cache` 전환은 모든 화면의 캐시 방식을 바꿔야 한다
- [x] **D3. 읽는 중의 화면 문구** - A. 그대로 둠 (2027-01-01). 얼마나 자주, 오래 생기는지 #91로 잰 뒤에 정한다

이 작업을 막는 열린 질문(OQ)은 없다.

## 검증

> 먼저 테스트 확인: 완료 (2027-01-01)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-22 | 단위 | 먼저 | `backend/src/test/java/bayes/module/web/service/DetailCacheRuleTest.java` | 통계 실패는 단계와 상관없이 false, `COLLECTED`는 통계가 있어도 false, 나머지 다섯 단계는 통계가 있으면 true, 보일 통계가 없는 이유(표본 부족, 섞임, 못 읽음)가 있는 것은 실패가 아니라 true |
| REQ-WEB-04, REQ-WEB-29 | 단위 | 먼저 | `frontend/src/lib/load-disclosure-detail.test.ts` | 정상 응답은 5분 캐시로 한 번만 부름, 잠깐의 상태면 캐시 없이 한 번 더 부르고 두 번째 값을 씀, 두 번째도 잠깐의 상태면 더 부르지 않음, 두 번째가 500이나 시간 초과면 첫 값을 씀, 두 번째가 404면 없는 공시 |
| REQ-WEB-17, REQ-WEB-22 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/web/DisclosureDetailApiIntegrationTest.java` | 읽은 공시는 `max-age=300, public`, 수집만 된 공시는 `no-store`, `FAILED`는 5분, 판정 여부가 JSON에 없음 |
| REQ-WEB-22 | 단위 | 나중 | `backend/src/test/java/bayes/module/web/service/DisclosureDetailQueryServiceTest.java` | 통계 조회가 예외를 던져도 공시를 돌려주고 굳지 않은 상태로 표시 |
| REQ-WEB-04 | 수동 | 나중 | 운영 빌드 + 목업 | 통계 실패로 한 번 연 뒤 목업을 정상으로 바꾸면 바로 통계가 보임. 정상 화면은 5분 안에 다시 열어도 백엔드 호출이 늘지 않음 |

## Deviation Log
- 뼈대: `backend/src/main/java/bayes/module/web/service/DetailCacheRule.java`
- 프론트는 이미 있는 `loadDisclosureDetail`을 그대로 불러 뼈대가 없다
- `load-disclosure-detail.ts`: 두 번째 호출은 2초까지만 기다린다 - 이유: 첫 호출과 같은 5초면 가장 나쁠 때 10초를 기다린다 (사용자 승인 2027-01-01)
- `disclosure-detail.ts`: `fetchDisclosureDetail`이 본문과 `settled`를 함께 돌려준다 - 이유: 헤더를 읽는 곳을 응답을 받는 곳 하나로 둔다
- `DisclosureDetailApiIntegrationTest.java`: 읽은 공시의 준비 값에 `CLASSIFIED`를 더했다 - 이유: 실제로는 원문을 다 읽으면 단계가 바뀐다. 전에는 `COLLECTED`로 남아 있었다
- 목업에 `MOCK_DETAIL=reading`을 더했다
