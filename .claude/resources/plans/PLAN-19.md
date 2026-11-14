# [PLAN-19] 공시 목록 폴링 주기와 DART 목록 조회

> 이슈: #19 / 브랜치: feat/19-dart-list-polling (base: feat/14-multimodule-skeleton, #18 머지 후 develop으로 rebase)
> 요구사항: REQ-COL-01, REQ-COL-02, REQ-COL-03, REQ-COL-04, REQ-COL-05, REQ-COL-06, REQ-COL-07, REQ-COL-08, REQ-COL-09, REQ-COL-12, REQ-COL-19, REQ-COL-20, REQ-COL-21, REQ-COL-22, REQ-COL-23, REQ-BASE-11, REQ-BASE-12, REQ-BASE-13, REQ-BASE-14, REQ-BASE-15, REQ-BASE-16

## 목표
수집 회차의 저장소 없는 부품을 만든다. 언제 돌지(주기 정책, 트리거), 무엇을 읽을지(DART `list.json`과 오류 변환), 어디서 멈출지(상장 필터, 페이지 종료 판정), 실패하면 어떻게 할지(오류별 대응)다.
회차 서비스 조립(Redis 본 것 판정, 저장, 이벤트, ShedLock, 앱 등록, 관리자 알림 실제 발송)은 다음 이슈다.

## 영향 범위
- 신규: `src/main/java/bayes/common/error/{ExternalSource,ExternalSourceException}.java` - 외부 오류 공통 예외 (명세 §6.1)
- 신규: `src/main/java/bayes/domain/disclosure/{RawDisclosure,DisclosurePage}.java`, `domain/disclosure/port/DisclosureSource.java` - 목록 행, 페이지, 포트
- 신규: `src/main/java/bayes/client/dart/{DartClientConfiguration,DartDisclosureSource,DartProperties}.java`, `client/dart/dto/DartListResponse.java` - `list.json` 호출, status 해석, 재시도
- 신규: `src/main/java/bayes/module/collector/scheduler/{PollIntervalPolicy,PollTrigger}.java`, `collector/config/CollectorPollProperties.java` - 주기 정책과 트리거
- 신규: `src/main/java/bayes/module/collector/service/{PageScan,CollectFailurePolicy,CollectFailureReaction}.java` - 페이지 종료 판정, 오류별 대응
- 신규: `src/test/resources/dart/list/*.json` - 녹화 응답 (사용자 제공, 인증 값 제거)
- 수정: `gradle/libs.versions.toml`, `build.gradle` - RestClient 스타터, Resilience4j Retry, WireMock 추가
- 수정: `requirements.md` 상태 (구현 시 WIP, 테스트 통과 시 DONE)

## 구현 계획

1. **common** (REQ-BASE-11)
   - `enum ExternalSource { DART, KIS, TELEGRAM, LLM }`
   - `ExternalSourceException extends BayesException`
     - `ExternalSourceException(ErrorCode errorCode, ExternalSource source, boolean retryable, Duration retryAfter, String externalStatus)`
     - `getSource()`, `isRetryable()`, `Optional<Duration> getRetryAfter()`(상대가 알려준 경우만), `Optional<String> getExternalStatus()`(D2, 외부 본문 상태 코드)
     - 메시지에 source와 externalStatus를 붙인다. 인증 값, URI는 넣지 않는다
2. **domain** (REQ-COL-07, REQ-COL-01)
   - `record RawDisclosure(String rceptNo, String corpCode, String corpName, String stockCode, String corpCls, String reportNm, String flrNm, LocalDate rceptDt, String rm)` + `boolean isListed()` (corp_cls Y, K만 true). 필드는 OpenDART 공시검색 개발가이드의 응답 필드만
   - `record DisclosurePage(int pageNo, int totalPage, List<RawDisclosure> rows)`
   - `interface DisclosureSource { DisclosurePage fetchPage(LocalDate date, int pageNo); }` - 실패는 `ExternalSourceException`, 013은 빈 페이지
3. **client.dart** (REQ-COL-01, REQ-COL-19, REQ-BASE-12~16)
   - `DartDisclosureSource`: `bgn_de = end_de = date`, `sort=date`, `sort_mth=desc`, `page_count=100`, `page_no`. corp_cls는 보내지 않는다
   - status 해석: 000 → 페이지, 013 → 빈 페이지, 010/011/012/901 → AUTH_FAILED(false), 020 → RATE_LIMITED(false), 800 → UNAVAILABLE(true), 그 밖 status → BAD_RESPONSE(false) (D4). 모두 externalStatus를 싣는다
   - 타임아웃, 5xx, 연결 실패 → UNAVAILABLE(true). Resilience4j Retry로 지수 백오프 2, 4, 8초(설정값) = 재시도 3회, 호출 최대 4번. status 기반 예외는 재시도하지 않는다
   - 역직렬화 실패 → BAD_RESPONSE(false), 재시도 안 함
   - 예외 메시지와 cause 체인에 요청 URI를 남기지 않는다. `RestClient` 예외 메시지에 `crtfc_key`가 든 URI가 포함되므로 cause로 감싸지 않고 예외 종류만 detail로 남긴다 (절대 규칙 F)
   - `DartProperties(baseUrl, apiKey, connectTimeout, readTimeout, retry)`, `DartClientConfiguration`이 `RestClient`를 안에서 만든다 (REQ-BASE-06). 앱 `@Import`는 다음 이슈
4. **module.collector.scheduler** (REQ-COL-02~06)
   - `PollIntervalPolicy(CollectorPollProperties)`: `Duration intervalAfter(LocalDateTime completedAt)` - 평일 07:00 이상 20:00 미만 60초, 평일 그 밖 10분, 토/일 30분, 공휴일은 요일만 본다
   - `LocalDateTime nextAfter(LocalDateTime completedAt)`: 완료 시각 + 간격, 그 사이에 더 짧은 주기 구간이 시작되면 그 시작 시각 (D1)
   - `PollTrigger(PollIntervalPolicy, Clock) implements Trigger`: `Instant nextExecution(TriggerContext)` - 첫 실행은 지금, 이후 직전 완료 시각 + 간격. `void apply(CollectFailureReaction)` - 다음 한 번의 간격 하한을 걸거나 수집을 멈춘다(멈추면 `null` 반환)
   - `CollectorPollProperties`: 간격 3종, 피크 시작/끝 시각, 020 간격(10분), 800 간격(5분). 배포 없이 바꿀 값이라 설정값
5. **module.collector.service** (REQ-COL-08, 09, 12, 19~23)
   - `PageScan`: 회차 하나의 페이지 진행 상태. `boolean shouldContinue(DisclosurePage page, int unseenCount)` - 최대 5페이지(상수, REQ-COL-08), 빈 페이지면 종료, 상장 필터 전 전체 행 기준 unseen으로 판정(REQ-COL-09), 연속 2페이지가 전부 본 것이면 종료(REQ-COL-12, PRE-02 확인 전), `pageNo >= totalPage`면 종료(D3)
   - `CollectFailurePolicy`: `CollectFailureReaction react(ExternalSourceException e)` → `record CollectFailureReaction(boolean alert, boolean stopCollection, Duration minNextInterval)`
     - RATE_LIMITED → 회차 중단, 알림, 다음 간격 하한 10분 / AUTH_FAILED → 알림, 수집 중단 / DART UNAVAILABLE 중 800 → 다음 간격 하한 5분 / 그 밖 → 회차 포기, 다음 주기 정상
     - 800과 타임아웃 구별은 D2

## 결정 필요
- [x] D1. 주기 경계 - 짧은 주기 구간에 들어가면 그 시작 시각으로 당긴다 (평일 06:55 완료 → 07:00, 일 23:50 → 월 00:00)
- [x] D2. 800과 재시도 소진 구별 - `ExternalSourceException`에 `externalStatus`(DART 본문 status, 없으면 null) 추가. 정책이 `"800"`을 보고 5분(수집 설정값). 020, 800 하한은 다음 한 번만 = max(정책 간격, 10분 또는 5분), 이후 정상 복귀
- [x] D3. `total_page` 사용 - `pageNo >= totalPage`면 다음 페이지를 부르지 않는다
- [x] D4. 표에 없는 status - 012, 901 → AUTH_FAILED(false), 그 밖 → BAD_RESPONSE(false)
- [x] D5. 011, 020, 800 응답 - 공식 개발가이드 문구로 합성, 파일명 `synthetic-`, 출처 기록
- [x] D6. 관리자 알림 - 대응 판정(`alert=true`)까지만. `AdminAlert` 포트와 발송은 회차 서비스 이슈. REQ-COL-20, 21은 WIP 유지

## 녹화 응답 요청 (사용자)
API 키를 셸 환경변수(`DART_API_KEY`)로 넣고 아래를 실행해 `src/test/resources/dart/list/`에 저장. 저장 전 본문에 키가 없는지 확인 (응답 본문에는 키가 들어가지 않는다).
1. `ok-page1.json`: 평일 하루, `page_no=1`, 코넥스(N) 또는 기타(E)가 섞인 날
2. `no-data-013.json`: 공시가 없는 날(예: 일요일 또는 미래 날짜)
3. `auth-010.json`: 일부러 틀린 키

## 검증

> 먼저 테스트 확인: 완료

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-BASE-11 | 단위 | 먼저 | `src/test/java/bayes/common/error/ExternalSourceExceptionTest.java` | errorCode, source, retryable 보존, BayesException 상속, retryAfter, externalStatus 없으면 empty, 있으면 값, 메시지에 source와 externalStatus |
| REQ-COL-07 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/RawDisclosureTest.java` | Y, K → 상장 / N, E, 빈 값 → 비상장 |
| REQ-COL-02~05 | 단위 | 먼저 | `src/test/java/bayes/module/collector/scheduler/PollIntervalPolicyTest.java` | 평일 06:59:59 → 10분, 07:00 → 60초, 19:59:59 → 60초, 20:00 → 10분 / 금 23:59:59 → 10분, 토 00:00 → 30분, 일 23:59:59 → 30분, 월 00:00 → 10분 / 공휴일(2026-12-25 금) 10:00 → 60초 / 경계 당김(`nextAfter`): 평일 06:55 → 07:00, 06:49 → 06:59, 일 23:50 → 월 00:00, 일 23:20 → 23:50, 금 19:59:30 → 20:00:30(긴 구간 진입은 당기지 않음) |
| REQ-COL-06, 20, 21, 22 | 단위 | 먼저 | `src/test/java/bayes/module/collector/scheduler/PollTriggerTest.java` | 첫 실행 = 지금, 직전 완료 + 정책 간격, 020 반응 뒤 한 번만 10분 하한 후 정상 복귀, 800 반응 뒤 5분, 하한이 정책 간격보다 짧으면 정책 간격, 중단 반응 뒤 `null` |
| REQ-COL-08, 09, 12 | 단위 | 먼저 | `src/test/java/bayes/module/collector/service/PageScanTest.java` | 5페이지 모두 신규 → 5에서 종료, 4에서는 계속 / 비상장만 있는 신규 페이지 → 계속 / 전부 본 페이지 1개 → 계속, 연속 2개 → 종료, 본 것-일부-본 것 → 계속 / 빈 페이지 → 종료 / totalPage 3에서 3페이지 → 종료, 2페이지 → 계속 |
| REQ-COL-19~23 | 단위 | 먼저 | `src/test/java/bayes/module/collector/service/CollectFailurePolicyTest.java` | RATE_LIMITED → 알림, 10분 하한 / AUTH_FAILED → 알림, 중단 / UNAVAILABLE + externalStatus 800 → 5분 하한, 알림 없음 / 재시도 소진 UNAVAILABLE, BAD_RESPONSE → 알림 없음, 하한 없음 |
| REQ-COL-01, 19, REQ-BASE-12~16 | 계약 | 나중 | `src/test/java/bayes/client/dart/DartDisclosureSourceContractTest.java` | 쿼리 파라미터(날짜, sort, sort_mth, page_count, page_no, corp_cls 없음), 000 녹화 응답 해석, 013 → 빈 페이지, 010/011/012/901 → AUTH_FAILED, 020 → RATE_LIMITED, 800 → UNAVAILABLE(true, externalStatus 800), 100/900 → BAD_RESPONSE, 모두 externalStatus, 5xx 3번 후 성공 → 4번 호출, 계속 5xx → UNAVAILABLE(true), 읽기 타임아웃, 깨진 JSON → BAD_RESPONSE, status 오류는 재시도 안 함(호출 1번), 예외 메시지와 cause에 키 없음 |

## Deviation Log
- 뼈대: `common/error/{ExternalSource,ExternalSourceException}.java`, `domain/disclosure/{RawDisclosure,DisclosurePage}.java`, `domain/disclosure/port/DisclosureSource.java`, `module/collector/config/CollectorPollProperties.java`, `module/collector/dto/{CollectFailureReaction,PageStep}.java`, `module/collector/scheduler/{PollIntervalPolicy,PollTrigger}.java`, `module/collector/service/{PageScan,CollectFailurePolicy}.java`
- `PageScan`: 계획의 `shouldContinue(page, unseenCount)` 대신 `PageStep next(page, unseenRceptNos)`. 이유: 개수만 받으면 REQ-COL-07과 09(필터 전 판정, 상장만 등록)를 한 곳에서 검증할 수 없다
- `CollectFailureReaction`, `PageStep`은 모듈 규칙에 따라 `service`가 아닌 `dto`에 둔다. 하한 없음은 `Duration.ZERO`
- `ExternalSourceException`: `detail` 인자를 받는 생성자 추가 - 이유: client 전송 오류에서 cause 대신 예외 종류, HTTP 상태를 메시지에 남기기 위해 (계획 3의 "예외 종류만 detail로")
- `DartDisclosureSource`: 4xx(5xx 아님)는 BAD_RESPONSE(false), 본문이 비었거나 `total_page`, `list`가 없거나 `rcept_dt` 형식이 틀리면 BAD_RESPONSE(false) - 이유: 계획에 없는 경우를 역직렬화 실패와 같은 범주로 처리
- `DartClientConfiguration`: `RestClient`는 Boot 자동 구성 빌더 대신 `RestClient.builder()` + `JdkClientHttpRequestFactory`(연결, 읽기 타임아웃)로 만든다. 재시도 대상은 `retryable && externalStatus 없음`(전송 오류만)
- 의존성: `spring-boot-starter-restclient`, `spring-boot-starter-jackson`, `resilience4j-retry` 2.4.0, `wiremock-standalone` 3.13.2(테스트)
- `DartDisclosureSource`: 본문 수신 중 IO 오류(연결 끊김, `RestClientException`의 원인이 `IOException`, `JacksonIOException`)는 UNAVAILABLE(true)로 분류해 재시도한다. 계약 테스트에서 발견한 결함 수정 - 이유: 계획 3은 "연결 실패 → UNAVAILABLE(true)"인데, 본문 읽기 도중 끊김이 BAD_RESPONSE(false)로 분류돼 재시도되지 않았다
- 계약 테스트: 녹화 응답은 보류하고 `src/test/resources/dart/list/synthetic-ok-page1.json`(공식 개발가이드 필드로 합성)과 코드 안 status 응답으로 작성했다. 실제 녹화로 한 번 더 확인하기 전까지 REQ-COL-01, 19, BASE-11~16은 WIP로 둔다
- `DartProperties`: `toString`을 재정의해 `apiKey`를 가린다 - 이유: record 기본 `toString`이 인증키를 그대로 출력한다 (security 리뷰, 절대 규칙 F)
- `DartDisclosureSource`: 목록 항목이 null이거나 `rcept_no`, `rcept_dt`가 없으면 BAD_RESPONSE(false)로 던진다 - 이유: `NullPointerException`이 `ExternalSourceException` 계약을 벗어나 `CollectFailurePolicy`를 거치지 않는다 (logic 리뷰)
- (#32) 실제 녹화는 000, 013, 010만 받았다. 010 녹화로 오류 본문이 `{status, message}` 두 필드뿐임을 확인해, 같은 모양으로 합성한 020, 800 등의 시나리오도 실제 형식과 같다고 보고 REQ-COL-01, 19, BASE-11~16을 DONE으로 바꿨다. 020, 800이 HTTP 200으로 오는지는 확인하지 못했다(800이 다른 형식이면 BAD_RESPONSE로 회차 포기, 020이 4xx로 오면 10분 하한과 알림이 빠진다)

## 다음 이슈로 넘기는 것
- 회차 서비스 계획서의 "결정 필요": 자정 전후 공백. 평일 23:55 회차와 00:05 회차 사이에 당일만 조회하면 23:55~24:00 접수 공시를 놓칠 수 있다. 선택지는 (a) 자정 직후 한 회차는 전날도 조회, (b) 그대로 둠. 추천 (a)
- REQ-COL-22의 "5분 후"는 D2의 `max(정책 간격, 5분)`이라 평일 피크에서만 5분이다. 비피크는 10분, 주말은 30분 뒤에 다시 시도한다
- 요청과 응답 로깅을 도입하는 이슈에서 인증 값 마스킹 인터셉터와 단위 테스트(`client.md`)를 완료 조건으로 둔다. `ExternalSourceException`에는 원본 cause를 붙이지 않는다
- 설정 연결(`application.yml`) 이슈에서 `DartProperties` 검증(apiKey 비어 있음, baseUrl https, `maxAttempts` 상한)과 백오프 상한, jitter를 같이 본다. 호출 한도 RateLimiter는 REQ-PRE-01 확인 뒤에 정한다
- 외부 문자열(`corpName`, `reportNm`, `rm`)을 텔레그램 HTML로 보낼 때는 이스케이프한다 (발송 이슈 점검 항목)
