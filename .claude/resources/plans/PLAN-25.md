# [PLAN-25] 수집 회차 서비스와 공시 저장

> 이슈: #25 / 브랜치: feat/25-collect-round-service
> 요구사항: REQ-COL-10, REQ-COL-11, REQ-COL-13, REQ-COL-14, REQ-COL-15, REQ-COL-16, REQ-COL-17, REQ-COL-18, REQ-COL-24, REQ-COL-32, REQ-COL-33, REQ-COL-34, REQ-COL-35, REQ-BASE-04, REQ-BASE-05, REQ-BASE-07, REQ-BASE-36, REQ-BASE-44, REQ-BASE-45, REQ-DB-01, REQ-DB-02, REQ-DB-04, REQ-DB-07, REQ-DB-08, REQ-DB-20, REQ-DB-21

## 목표
#19의 부품(주기 정책, 트리거, DART 목록 조회, 페이지 판정, 오류 대응)을 이어 app-server에서 실제로 도는 수집 회차를 만든다. 새 공시를 DB에 한 번만 저장하고 이벤트를 한 번만 발행한다. 저장에 필요한 스키마(V1, V2)와 저장소, Redis 본 것 판정, ShedLock, 안전망(REQ-COL-32), 자정 직후 전날 읽기(REQ-COL-33)를 함께 다룬다.

## 영향 범위
- 신규: `src/main/resources/db/migration/V1__skeleton.sql`(shedlock, Spring Batch 6 공식 `schema-postgresql.sql` 그대로), `V2__collector.sql`(`disclosure`, D2)
- 신규: `domain/disclosure/{Disclosure, ProcessingStage}.java`, `domain/disclosure/port/{DisclosureRepository, SeenFilter}.java`, `domain/event/DisclosureCollectedEvent.java`, `domain/notify/{AlertLevel}.java`, `domain/notify/port/AdminAlert.java`
- 신규: `persistence/` - `PersistenceConfiguration`, `JdbcDisclosureRepository`, `RedisSeenFilter`
- 신규: `module/collector/service/` - `RoundPlanner`(이번 회차에 무엇을 읽을지), `CollectRoundService`(회차 실행), `dto/{RoundPlan, RoundTarget, CollectResult}`
- 신규: `module/collector/scheduler/` - `SchedulingConfigurer`로 `PollTrigger` 등록, ShedLock 적용, 결과의 실패 반응을 트리거에 넘김
- 신규: `app/server/config/` - `@EnableScheduling`, ShedLock `LockProvider`, `@Import(PersistenceConfiguration, DartClientConfiguration)`, 임시 `LoggingAdminAlert` (D1)
- 신규: `src/main/resources/application.yml`, `application-local.yml`, 레포 루트 `.env.example`
- 신규: `src/integrationTest/` - Testcontainers(PostgreSQL 16, Redis) 공통 설정. 세 실행 단위의 기존 기동 테스트도 이 설정을 쓴다(단일 클래스패스라 세 앱 모두 DataSource 자동 구성이 붙는다)
- 수정: `module/collector/service/PageScan.java` - 안전망용 생성 방법 추가. 기존 생성자 동작과 #19의 먼저 테스트는 그대로
- 수정: `client/dart/DartProperties.java`, `module/collector/config/CollectorPollProperties.java` - `@Validated` 검증, 안전망 간격과 시간 상한 설정 추가
- 수정: `app/server/ServerApplication.java` - `scanBasePackages`에 `bayes.module.collector`
- 수정: `gradle/libs.versions.toml`, `build.gradle` - JPA, JDBC, Flyway(PostgreSQL), PostgreSQL 드라이버, Data Redis, ShedLock(Spring, JDBC provider), Testcontainers. Spring Boot 4.1 호환 버전을 확인해 고정한다
- 수정: `requirements.md` - 결정 반영(아래), 구현 시 WIP, 테스트 통과 시 DONE

이 작업에서 QueryDSL을 쓸 곳은 없다(저장은 JDBC). OQ-05는 이 작업과 무관하다.
복구 스케줄러(REQ-BASE-47~49)와 처리 단계 전이 규칙(REQ-BASE-46)은 분류 단계에서 다룬다. OQ-12는 그때 정한다.
관리자 알림의 텔레그램 발송(REQ-BASE-37, 38)은 #34에서 한다. REQ-COL-20, 21은 그때까지 WIP다.

## 구현 계획

1. **domain** (REQ-COL-16, 24, 34, BASE-45, DB-20)
   - `enum ProcessingStage { COLLECTED, CLASSIFIED, SUMMARIZED, COMPLETED, FAILED, BACKFILLED }` - 값만
   - `Disclosure` 엔티티
     - `static Disclosure collect(RawDisclosure row, Clock clock)`: 원본 필드 복사, `reportNm`은 끝 공백 제거(D6), `firstSeenAt`, `stageUpdatedAt` = `Clock`, `processingStage = COLLECTED`, `retryCount = 0`, `isCorrection` = `reportNm`이 정정 접두사 8개 중 하나로 시작(D7)
     - getter: `getRceptNo()`, `getReportNm()`, `getFirstSeenAt()`, `getStageUpdatedAt()`, `getProcessingStage()`, `getRetryCount()`, `isCorrection()` 등
   - 포트
     - `DisclosureRepository { boolean insertIfAbsent(Disclosure d); }`
     - `SeenFilter { Set<String> unseen(LocalDate date, Collection<String> rceptNos); void markSeen(LocalDate date, Collection<String> rceptNos); }` - 계약: 오류는 던지지 않는다. `unseen` 실패 시 전부 반환, `markSeen` 실패는 무시 (D3, REQ-COL-11)
     - `AdminAlert { void send(AlertLevel level, String title, String detail); }` - 계약: 실패를 예외로 올리지 않는다
   - `record DisclosureCollectedEvent(String rceptNo)`
2. **persistence** (REQ-COL-10, 11, 13, DB-01, 02, 04, 07, 08, 21)
   - V1, V2 마이그레이션. `disclosure`의 `type_code`는 FK 없이 둔다(D2)
   - `JdbcDisclosureRepository.insertIfAbsent`: `INSERT … ON CONFLICT (rcept_no) DO NOTHING`, 영향 행 수 1이면 true
   - `RedisSeenFilter`: 키 `collector:seen:{yyyyMMdd}`, `unseen`은 `SMISMEMBER`, `markSeen`은 `SADD` + TTL 3일
3. **module.collector.service** (REQ-COL-11, 14, 15, 18, 20, 21, 32, 33, BASE-44)
   - `RoundPlanner.plan(LocalDateTime now, LocalDateTime lastSweepAt, LocalDate lastRoundDate) → RoundPlan(List<RoundTarget>)`, `RoundTarget(LocalDate date, boolean fullSweep)`
     - 기본: 당일 일반 읽기 하나
     - 안전망(REQ-COL-32): 평일 07:00 이상 20:00 미만이고 직전 안전망 후 10분(설정값) 이상이면 당일을 전체 읽기로
     - 전날 읽기(REQ-COL-33, D4): `lastRoundDate`가 있고 오늘보다 이전이면 그 날짜 전체 읽기를 앞에 더한다
   - `PageScan.fullSweep()`: 5페이지 상한과 본 것 페이지 종료 없이 `total_page`까지(빈 페이지면 종료)
   - `CollectRoundService.collectRound() → CollectResult(int registered, int pagesRead, CollectFailureReaction failure)`
     - `Clock`으로 지금 시각, 서비스가 직전 안전망 시각과 직전 회차 날짜를 기억한다(인스턴스 메모리. 두 인스턴스면 안전망이 조금 더 자주 돌 수 있지만 잠금으로 동시 실행은 없다)
     - 대상마다 페이지 루프: DART 호출(트랜잭션 밖) → `unseen` → 상장 행만 행마다 짧은 트랜잭션으로 `insertIfAbsent`, 삽입됐으면 같은 트랜잭션에서 이벤트 발행 → 처리한 행 `markSeen`
     - 시간 상한: 일반 45초, 안전망 120초(설정값, D5). 넘으면 남은 페이지를 읽지 않고 끝낸다
     - `ExternalSourceException`은 `CollectFailurePolicy`로 반응을 정한다. `alert`이면 `AdminAlert.send`, 반응은 결과에 담아 돌려준다(트리거 적용은 스케줄러)
4. **module.collector.scheduler** (REQ-COL-17, 18)
   - `SchedulingConfigurer`로 `PollTrigger` 등록. 실행은 서비스 호출, 결과의 반응을 `PollTrigger.apply`에 넘기기만
   - ShedLock 하나(`collector-poll`), `lockAtMostFor`는 안전망 상한보다 길게
5. **app.server** (REQ-BASE-04, 05, 07, 36)
   - `@EnableScheduling`, `LockProvider`(JDBC), `@Import`, `scanBasePackages` 추가, `LoggingAdminAlert`(ERROR 로그, #34에서 교체)
   - `application.yml`: DART, 수집 주기, 회차 상한, 안전망 간격과 상한, Redis, DataSource. 시크릿은 환경변수 이름만(`.env.example`)
   - 설정 검증: `DartProperties`(apiKey 비어 있지 않음, baseUrl https, `maxAttempts` 1~5), `CollectorPollProperties`(간격 양수, peakStart < peakEnd)
   - app-batch, app-sender에는 `@EnableScheduling`을 두지 않는다

## 결정 필요
- [x] D1. 관리자 알림 텔레그램 발송 - 별도 이슈(#34). 이 작업은 `AdminAlert` 포트와 호출, 임시 `LoggingAdminAlert`까지. 이유: 봇 이름 선점(REQ-PRE-07) 전이고 토큰 시크릿, URL 경로 토큰 마스킹, 보안 리뷰가 따라온다
- [x] D2. V2 범위 - `disclosure`만. `type_code` FK와 `disclosure_type`, `stock_master`는 그 단계 마이그레이션에서. 이유: 종목 마스터 출처(PRE-06) 미정, 유형 정규식은 분류 단계의 일
- [x] D3. Redis 본 것 표시 시점 - `SMISMEMBER`로 판정하고 DB 저장(또는 이미 있음 확인) 뒤 `SADD`. 이유: 먼저 표시하면 DB 저장이 실패한 공시가 영영 빠진다. REQ-COL-10 문구 변경
- [x] D4. 자정 전후 공백 - 날짜가 바뀐 뒤 첫 회차에서 전날 목록을 끝까지 한 번 읽는다. REQ-COL-33 신설
- [x] D5. 안전망 잠금과 시간 상한 - 일반 회차와 같은 잠금, 안전망만 별도 상한(기본 120초, 설정값). 이유: 공시가 몰리는 날에도 끝까지 읽는다. REQ-COL-32에 반영
- [x] D6. `report_nm` 끝 공백 - 저장할 때 지운다. REQ-COL-34 신설
- [x] D7. 정정 접두사 - 개발가이드의 8개 모두: `[기재정정]`, `[첨부정정]`, `[첨부추가]`, `[변경등록]`, `[연장결정]`, `[발행조건확정]`, `[정정명령부과]`, `[정정제출요구]`. 이유: 모두 이미 나온 보고서를 고치거나 덧붙이는 표기다. REQ-COL-24 문구 변경

## 검증

> 먼저 테스트 확인: 완료 (2026-11-14)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-COL-16, 24, 34, BASE-45 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/DisclosureTest.java` | 고정 Clock으로 collect → firstSeenAt, stageUpdatedAt = Clock, COLLECTED, retryCount 0, 원본 필드 복사 / 접두사 8개 각각 → 정정, 접두사가 가운데에 있거나 없으면 정정 아님 / 끝 공백 제거, 앞과 가운데 공백은 유지 |
| REQ-COL-32 | 단위 | 먼저 | `src/test/java/bayes/module/collector/service/PageScanTest.java` (시나리오 추가) | 안전망 스캔: 전부 본 페이지가 연속 2개여도 계속, 6페이지 이상 계속, `total_page`에서 종료, 빈 페이지에서 종료. 기존 시나리오는 그대로 |
| REQ-COL-32, 33 | 단위 | 먼저 | `src/test/java/bayes/module/collector/service/RoundPlannerTest.java` | 평일 06:59:59 → 안전망 없음, 07:00 → 안전망 / 19:59:59 → 안전망, 20:00 → 없음 / 직전 안전망 후 9분 59초 → 없음, 10분 → 있음, 직전 안전망 없음 → 있음 / 토, 일 → 없음 / 직전 회차가 전날 → 전날 전체 + 당일, 직전 회차가 당일 → 당일만, 직전 회차 없음(기동 직후) → 당일만 |
| REQ-COL-11, 15, 18, 20, 21, BASE-44 | 단위 | 먼저 | `src/test/java/bayes/module/collector/service/CollectRoundServiceTest.java` | 가짜 포트(목록, 저장소, 본 것, 알림, 이벤트)로: 새 상장 행만 저장, 삽입된 건만 이벤트 / 저장 뒤에만 markSeen, 저장 실패 행은 markSeen 안 함 / 본 것 판정이 전부 신규를 돌려줘도 5페이지에서 종료 / 020 → 중단, 알림, 반응 하한 10분 / 010 → 알림, 수집 중단 반응 / 일반 회차 45초 상한 초과 시 남은 페이지를 읽지 않음, 안전망은 120초까지 / 전날 전체 + 당일 계획이면 두 날짜를 순서대로 읽음 |
| REQ-BASE-36 | 단위 | 나중 | `src/test/java/bayes/client/dart/DartPropertiesTest.java`, `src/test/java/bayes/module/collector/config/CollectorPollPropertiesTest.java` | apiKey 빈 값, http 주소, maxAttempts 0과 6 → 검증 실패, 1과 5 → 통과 / peakStart ≥ peakEnd → 실패 |
| REQ-COL-13, DB-01, 02, 04, 07, 08, 21 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcDisclosureRepositoryIntegrationTest.java` | Flyway V1, V2 적용 / 처음 삽입 true, 같은 rcept_no 두 번째 false / 시각 컬럼 timestamptz, CHECK가 enum 값과 같음 / shedlock, Batch 메타 테이블 존재 |
| REQ-COL-10, 11 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/RedisSeenFilterIntegrationTest.java` | 키 이름과 TTL 3일 / markSeen 전에는 unseen, 후에는 seen / Redis 중지 시 unseen은 전부, markSeen은 예외 없음 |
| REQ-COL-14, 15, 17, BASE-04, 05, 07 | 통합 | 나중 | `src/integrationTest/java/bayes/module/collector/CollectRoundIntegrationTest.java` | WireMock DART + Testcontainers: 회차 두 번 → 저장과 이벤트 한 번 / 회차 두 개 동시 실행 → 이벤트 한 번 / ShedLock 잠금 중이면 회차가 돌지 않음 / app-server 컨텍스트에만 스케줄링, app-batch에는 수집 스케줄러 없음 |

## Deviation Log
- 뼈대: `domain/disclosure/{Disclosure, ProcessingStage}.java`, `domain/disclosure/port/{DisclosureRepository, SeenFilter}.java`, `domain/event/DisclosureCollectedEvent.java`, `domain/notify/AlertLevel.java`, `domain/notify/port/AdminAlert.java`, `module/collector/config/CollectorRoundProperties.java`, `module/collector/dto/{RoundPlan, RoundTarget, CollectResult}.java`, `module/collector/service/{RoundPlanner, CollectRoundService}.java`, `PageScan.fullSweep()`
- 설정: 회차 상한, 안전망 간격, 안전망 상한은 `CollectorPollProperties`에 더하지 않고 새 `CollectorRoundProperties`(`collector.round`)로 뒀다 - 이유: #19의 주기 설정과 픽스처, 먼저 테스트를 건드리지 않는다
- 의존성: 뼈대 컴파일을 위해 `spring-tx`만 먼저 추가했다. JDBC, JPA, Flyway, Redis 스타터는 구현에서 추가한다(자동 구성이 기존 기동 테스트를 바꾸므로)
- `CollectResult.failure`는 `Optional<CollectFailureReaction>`
- 본 것 표시 범위: 저장했거나 이미 있거나 비상장인 행 모두. 비상장 행을 표시하지 않으면 늘 신규로 보여 REQ-COL-12 종료 판정이 서지 않는다. 저장 중 예외는 회차 밖으로 던지고 그 행은 표시하지 않는다
- 아키텍처 규칙(사용자 승인 2026-11-14): `Disclosure`의 Lombok `@Getter`, `@NoArgsConstructor`가 바이트코드에 `@lombok.Generated`를 남겨 REQ-ARCH-04 규칙이 실패했다. domain 순수성 규칙의 허용 패키지에 `lombok..`을 더했다(#14에서 확인받은 규칙 파일 한 줄). Lombok은 컴파일 때만 쓰여 실행 시 의존이 없다. `domain.md`, REQ-ARCH-04 문구도 함께 고쳤다
- 의존성: JPA 스타터(Hibernate)는 넣지 않았다 - 이유: 이 작업의 저장은 JDBC뿐이고 JPA로 읽는 코드가 없다. `Disclosure`에는 JPA 표준 애노테이션만 붙였고(`jakarta.persistence-api`), 런타임은 JPA 조회가 처음 생기는 분류 단계에서 추가한다. `PersistenceConfiguration`도 포트 구현 스캔만 한다
- 의존성: `spring-boot-starter-validation` 추가 - 이유: `@Validated` 설정 검증(REQ-BASE-36)에 Bean Validation 구현이 필요하다. 뼈대용 `spring-tx`는 `spring-boot-starter-jdbc`가 가져오므로 뺐다
- 의존성: ShedLock은 `shedlock-spring`(애노테이션) 대신 `shedlock-provider-jdbc-template`만 쓴다 - 이유: 폴링이 `@Scheduled`가 아니라 `PollTrigger`로 등록돼 애노테이션 방식이 맞지 않는다. `CollectorPollScheduler`가 `LockingTaskExecutor`로 회차를 감싼다. `lockAtMostFor`는 설정값이 아니라 `max(회차 상한, 안전망 상한) + 3분`으로 코드에서 계산해 REQ-COL-18의 "상한보다 길다"가 항상 성립한다. 버전은 7.11.0(Spring Boot 4.1.2 기준 빌드)
- `DartProperties`: base-url은 https만 허용하되 로컬호스트(`localhost`, `127.0.0.1`, `[::1]`)는 http를 허용한다 - 이유: 통합 테스트가 WireMock(http)을 쓴다. 인증키가 쿼리에 실리므로 원격 http는 막는다. 검증 표의 "http 주소 → 실패"는 원격 주소 기준으로 쓴다
- `CollectRoundService`: 본 것 표시는 그 페이지에서 처음 본 것으로 판정된 행에만 한다(이미 표시된 행은 다시 보내지 않는다)
- `CollectRoundService`: 회차에 전체 읽기 대상이 하나라도 있으면 안전망 상한(120초)을 회차 전체에 적용한다. 일반 대상만 있으면 45초다. 상한은 회차 시작부터 잰다
- `CollectRoundService`: 직전 회차 날짜와 직전 안전망 시각은 회차를 시작할 때 갱신한다 - 이유: 전날 읽기(REQ-COL-33)와 안전망이 실패하거나 상한에 걸려도 다음 회차에 곧바로 되풀이하지 않는다(전날 읽기는 한 번, 안전망은 10분 뒤). 두 값은 인스턴스 메모리에 있어 재기동 직후 첫 회차에는 전날 읽기가 없다
- `CollectRoundService`: `ExternalSourceException`을 잡아 결과로 돌려주는 자리에서 WARN으로 한 번 기록한다 - 이유: 예외가 여기서 끝나 경계 처리기까지 올라가지 않는다
- `Disclosure.collect`: 접수번호, 회사코드, 회사명, 보고서명이 null이면 `BayesException(INVALID_INPUT)` - 이유: `domain.md`의 "필수 값 검증은 팩토리 안에서"
- #19 부품(`PollIntervalPolicy`, `PollTrigger`, `CollectFailurePolicy`)과 `RoundPlanner`에 `@Component`, `CollectRoundService`에 `@Service`를 붙였다. 설정 record 등록은 `module/collector/config/CollectorConfig` (REQ-BASE-04)
- `LoggingAdminAlert`: 수준별로 ERROR, WARN, INFO 로그를 남긴다 (#34에서 텔레그램 구현으로 교체)
- V2: `disclosure` 인덱스는 넣지 않았다 - 이유: REQ-DB-09는 이 계획의 요구사항이 아니고 아직 그 인덱스를 쓰는 조회가 없다
- `application-local.yml`: DB 주소와 Redis 호스트의 로컬 기본값만 둔다. 계정과 DART 키는 환경변수(`.env.example`)
- 통합 테스트 기반: `@BayesIntegrationTest`(`@SpringBootTest` + `test` 프로필 + 컨테이너 설정), `TestcontainersConfig`(PostgreSQL 16, Redis 7 컨테이너를 JVM에서 한 번만 띄워 세 컨텍스트가 공유), `StoppedPollingConfig`(app-server 컨텍스트가 뜨자마자 실제 DART를 부르지 않게 멈춘 `PollTrigger`를 `@Primary`로 등록), `application-test.yml`. 기존 기동 테스트 3개는 애노테이션만 바꿨고 검증 내용은 그대로다
- `application.yml`: 필수 값은 `${DART_API_KEY:}`처럼 빈 기본값을 둔다 - 이유: 기본값 없이 `${이름}`만 쓰면 Spring Boot 설정 바인딩이 못 푼 자리표시자를 문자 그대로 값으로 넣어, 환경변수가 없어도 기동이 실패하지 않는다(임시 조립 테스트로 확인). 빈 값이 되면 `@NotBlank`와 DataSource, Redis 구성에서 기동이 실패한다 (REQ-BASE-36)
- 환경변수 이름: `DART_API_KEY`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `REDIS_PORT` - 이유: 시크릿 출력 차단 훅이 `DART_`, `DB_` 접두사를 기준으로 막는다
- 나중 테스트에 더할 시나리오(검증 표에 없음): 기본 `application.yml`로 수집 모듈이 조립되고 값이 바인딩됨, 인증키가 없으면 기동 실패, 원격 http 주소면 기동 실패, 로컬호스트 http는 허용. 구현 중 임시 테스트로 확인했고 `write-test`(나중)에서 정식 테스트로 넣는다
- 나중 테스트: 검증 표 외에 `ServerConfigurationBindingTest`(기본 `application.yml`로 수집 모듈 조립, 값 바인딩, 인증키 없음과 원격 http면 기동 실패, 로컬호스트 http 허용)와 세 실행 단위 기동 테스트의 스케줄링 확인(REQ-BASE-07)을 더했다. 이 테스트의 조립용 설정 클래스에는 `@Configuration`을 붙이지 않는다 - 이유: integrationTest 클래스패스에서 `ServerApplication`의 컴포넌트 스캔(`bayes.app.server`)이 가짜 빈을 집어 간다
- 나중 테스트: 회차 통합 테스트는 WireMock 서버를 정적 필드로 한 번만 띄운다 - 이유: JUnit 확장은 `@Nested` 클래스마다 다른 포트로 다시 띄워 캐시된 컨텍스트의 DART 주소와 어긋난다
- 나중 테스트: 테스트 사이에 `shedlock` 행을 지우지 않고 만료만 시킨다 - 이유: ShedLock이 한 번 본 잠금 행은 있다고 기억하고 UPDATE만 해서, 행을 지우면 잠금을 얻지 못한다. 운영에서는 행을 지우지 않는다
- 상태: REQ-DB-20(JPA 연관관계 미사용)은 검증 방법이 "아키텍처"인데 ArchUnit 규칙이 없어 WIP로 남긴다. 지금 코드에 연관관계 애노테이션은 없다
- 상태: REQ-COL-18의 "`lockAtMostFor`는 상한보다 길다"는 코드에서 `max(상한) + 3분`으로 계산해 성립시키고, 테스트는 회차 시간 상한 쪽만 본다

## 리뷰 반영 (2026-11-14, 사용자 승인)
- L1 (REQ-COL-17): `lockAtLeastFor`를 0에서 "다음 회차까지의 최소 간격 - 5초"로 바꿨다. 간격은 `PollIntervalPolicy.nextAfter`로 구해 피크 경계 당김(06:55 → 07:00)도 반영한다. `lockAtMostFor`는 `max(긴 쪽 상한, lockAtLeastFor) + 3분`. 이유: 0이면 인스턴스 둘이 엇갈려 한 주기에 두 번 폴링한다. 남는 한계: 020, 010 반응(`PollTrigger.apply`)은 회차를 돈 인스턴스에만 걸린다
- L2 (REQ-COL-33): 전날 대상을 끝까지 읽었을 때만 직전 회차 날짜를 넘긴다. 실패나 시간 상한으로 못 끝내면 다음 회차에서 다시 읽는다. 앞의 "전날 읽기는 한 번만" 결정을 뒤집는다 - 이유: 한 번의 점검이나 시간 초과로 자정 직전 접수분이 영구히 빠진다
- L3 (REQ-COL-35 신설): `Disclosure.collect`의 `BayesException`(필수 값 누락)과 저장의 `DataIntegrityViolationException`은 그 행만 건너뛰고 관리자 알림 후 본 것으로 둔다. 그 밖의 `DataAccessException`(연결 장애 등)은 관리자 알림 후 회차 밖으로 던진다. 확인받은 먼저 테스트(저장 실패는 표시하지 않는다)는 일시 오류 쪽 시나리오라 그대로 통과한다. 알림 중복 제거(REQ-BASE-38)는 #34
- L4 (REQ-COL-18): `CollectorPollSchedulerTest`에 `lockAtMostFor`가 "안전망 상한 + DART 호출 한 번의 최악 70초"보다 긴지 검증을 더했다
- S1 (보안): 마스킹 인터셉터(REQ-BASE-53)는 요청 로깅을 도입하는 이슈로 넘기고, 그때까지 `application.yml`에서 `org.springframework.web.client`, `org.springframework.http.client`를 INFO, `jdk.httpclient`를 OFF로 고정한다
- S2 (보안): `DartProperties.apiKey`에 `@Pattern("[0-9A-Za-z]{40}")`. 키에 `{` 같은 문자가 있으면 URI 템플릿 예외 메시지로 키 조각이 새어 나갈 수 있다. 테스트용 가짜 키도 40자리 영숫자로 바꿨다
- S3 (보안): 로컬호스트 http 허용은 운영에서도 그대로 둔다. 루프백이라 키가 밖으로 나가지 않는다
- 테스트: 확인받은 먼저 테스트는 바꾸지 않았다. `CollectRoundServiceTest`에는 새 묶음(전날 재시도, 저장할 수 없는 행)만 더했고, 가짜 저장소에 던질 예외를 고르는 메서드를 더했다(기존 `failOn(rceptNo)` 동작은 같다)
- S2 보완 (보안 재리뷰): `apiKey`의 `@Pattern`을 `@AssertTrue isApiKeyWellFormed()`로 바꿨다 - 이유: Spring Boot 4.1.2에서 실제로 기동해 보니 `@Pattern` 위반 시 기동 실패 리포트와 예외 메시지에 잘못된 키 값이 그대로 찍혔다(오타 키도 진짜 키와 거의 같다). `@AssertTrue`는 `false`만 남긴다. `DartPropertiesStartupTest`가 실제 기동으로 "기동 실패, 키 값 없음"을 지킨다
- 보안 재리뷰 낮음: 건너뛴 행의 접수번호는 14자리 숫자일 때만 로그와 알림에 남기고, 아니면 `invalid`로 바꾼다 - 이유: 외부 값의 개행이나 긴 문자열이 로그에 그대로 들어가지 않게
- 남는 위험(기록만): 운영에서 `LOGGING_LEVEL_*` 환경변수로 HTTP 클라이언트 로그를 DEBUG로 올리면 S1 가드가 풀린다. 마스킹 인터셉터(REQ-BASE-53)를 넣는 이슈에서 해소한다

## 재리뷰 반영 (2026-11-14, 사용자 승인)
- 1 [높음] (REQ-COL-33, 18): L2 이후 전날 읽기가 계속 실패하면 당일 수집이 무기한 멈췄다(전날에서 오류가 나면 당일을 읽지 않고, 다음 회차도 전날부터 다시 시작). 전날 대상을 따로 처리한다: 끝까지 읽으면 날짜를 넘기고, 시간 상한이나 일시 장애면 다음 회차에 다시 읽고 당일은 계속 읽는다. 호출 한도(020), 인증(010, 011), 점검(800)처럼 회차를 멈추는 반응이면 지금처럼 멈춘다. 다시 해도 안 되는 오류(응답 해석 실패 등)면 관리자 알림 후 그 날을 포기한다. 시간 상한은 대상마다 따로 잰다(일반 45초, 전체 읽기 120초). 확인받은 먼저 테스트는 모두 대상이 하나뿐인 회차라 결과가 같다
- 2 [높음]: 위 "S2 보완"으로 해소
- 3 [중간] (REQ-COL-33): 직전 회차가 이틀 이상 전이면 그 하루만 읽는 현재 동작을 유지한다 - 이유: 확인받은 먼저 테스트("직전 회차가 며칠 전이어도 바로 전 회차 날짜 하나만 더 읽는다")와 요구사항 문구. 이틀 넘는 공백은 앱이 오래 멈춘 경우라 백필(REQ-COL-29)로 메운다. 1번 수정으로 당일 수집이 막히지 않아 이런 공백이 생길 일도 줄었다
- 4 [낮음] 한계: 직전 회차 날짜는 인스턴스 메모리에 있어, 재시작하면 "전날 다시 읽기" 상태가 사라진다(재시작 후 첫 회차는 전날을 읽지 않는다)
- 5 [낮음] (REQ-COL-17, 18): `lockAtMostFor = max(대상 두 개 상한 + 3분, lockAtLeastFor)`. 여유 3분을 최소 유지 시간 쪽에 붙이지 않는다 - 이유: 회차 도중 죽은 뒤 재기동하면 한 주기를 더 놓쳤다. 나중 테스트의 비교를 `>=`로 바꾸고, 최대 시간 검증은 대상 두 개 기준으로 고쳤다
- 6 [낮음] (REQ-COL-35): 건너뛰기 대상을 `Disclosure.collect`의 `BayesException`과 저장의 `DataIntegrityViolationException`으로 좁혔다 - 이유: `ExternalSourceException`도 `BayesException`의 하위라, 나중에 동기 리스너가 외부 오류를 던지면 그 행이 영구히 빠질 수 있었다
- 테스트: `CollectRoundServiceTest`에 새 묶음 `PreviousDayIsolation`(포기, 일시 장애, 시간 상한) 3개를 더했다. 확인받은 먼저 테스트는 바꾸지 않았다
