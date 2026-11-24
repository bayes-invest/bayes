# [PLAN-39] 과거 5년치 공시 백필 배치

> 이슈: #39 / 브랜치: feat/39-disclosure-backfill
> 요구사항: REQ-COL-29, REQ-COL-30, REQ-COL-36, REQ-DB-07, REQ-COL-24, REQ-COL-34, REQ-STAT-28, REQ-STAT-30, REQ-PRE-01(호출량 근거)

## 목표
게이트 1 통계의 표본이 될 과거 5년치 공시를 app-batch 잡으로 적재한다. 실시간 수집과 같은 저장 규칙(정정 판정, 보고서명 공백 제거, 중복 방지 저장)을 쓰되 `BACKFILLED`로 저장하고 이벤트를 내지 않아, 요약과 발송 경로에 섞이지 않게 한다. 실시간 수집과 DART 하루 호출 한도를 나눠 쓰므로 호출량을 관리하고, 중단되면 이어서 적재한다.

관련하지만 막지 않는 열린 질문: OQ-11(백필 공시의 D0)과 OQ-22(공시 당시 시장 구분의 출처)는 통계 단계에서 정한다. 이 작업은 `d0`와 당시 시장을 채우지 않는다.

## 선행 조건
- (충족, 2026-11-24) PR #36 머지. 잡 실패와 호출 한도 초과 때 관리자 알림(REQ-STAT-28)을 보내려면 `AdminAlert` 텔레그램 구현이 app-batch에도 있어야 한다. 머지 뒤 이 브랜치를 develop에 맞춘다

## 영향 범위
- 신규: `domain/disclosure/DisclosureCategory.java` - 백필 대상 공시 유형(pblntf_ty) (D2)
- 수정: `domain/disclosure/Disclosure.java` - `corpCls` 필드, `backfill` 팩토리
- 신규: `src/main/resources/db/migration/V2_1__disclosure_corp_cls.sql` - `disclosure.corp_cls` 컬럼 추가. V3은 가격 단계 몫이라(REQ-DB-03) 수집 단계의 보강을 V2_1로 둔다
- 수정: `persistence/sql/DisclosureSql.java`, `persistence/JdbcDisclosureRepository.java` - `corp_cls` 저장
- 수정: `domain/disclosure/port/DisclosureSource.java` - 공시 유형을 지정하는 조회
- 수정: `client/dart/DartDisclosureSource.java` - `pblntf_ty` 쿼리
- 신규: `app/batch/backfill/` - 잡 설정, 날짜 읽기, 날짜별 조회와 저장, 호출 예산, 설정
- 수정: `app/batch/BatchApplication.java` - persistence, DART, 텔레그램 설정 `@Import`
- 수정: `build.gradle` - `spring-boot-starter-batch` (메타 테이블은 V1에 있음, REQ-DB-04)
- 수정: `application.yml` - `backfill.*` 설정, 배치 스키마 자동 생성 끔
- 수정: `requirements.md` - 상태 갱신, D1 결정 반영

## 구현 계획

1. **domain**
   - `Disclosure`에 `corpCls`를 더한다. `collect`(실시간)와 `backfill` 모두 행의 `corp_cls`를 남긴다 (REQ-COL-36, REQ-DB-07)
   - `Disclosure.backfill(RawDisclosure row, Clock clock)`: `collect`와 같은 필수 값 검사, 정정 판정(REQ-COL-24), 보고서명 끝 공백 제거(REQ-COL-34)를 하고, `first_seen_at`은 NULL, `processing_stage`는 `BACKFILLED`로 만든다 (REQ-COL-29)
   - `DisclosureCategory`: 백필 대상 공시 유형. 값은 D2를 따른다
   - `DisclosureSource.fetchPage(LocalDate date, DisclosureCategory category, int pageNo)`: 유형을 지정한 목록 조회. 기존 `fetchPage(date, pageNo)`는 실시간 수집용으로 그대로 둔다
2. **persistence**: V2_1 마이그레이션으로 `corp_cls char(1)`(NULL 허용, 기존 행은 NULL)을 더하고 저장 SQL에 넣는다 (REQ-DB-07)
3. **client.dart**: 유형 조회는 `pblntf_ty` 쿼리를 더한다. 오류 해석과 재시도는 기존과 같다
4. **app.batch.backfill**
   - `BackfillDates.between(LocalDate from, LocalDate to)`: 양 끝을 포함한 날짜 목록을 D4 순서로 돌려준다. `from`이 `to`보다 뒤면 `INVALID_INPUT` (REQ-COL-29)
   - `CallBudget(int limit)`: `boolean tryUse()`는 사용한 호출 수가 한도 미만이면 하나를 쓰고 true, 한도에 닿았으면 false (D3)
   - `BackfillRowFilter.accepts(RawDisclosure row)`: 종목코드(공백 제외)가 있고 `corp_cls`가 Y, K, E면 true (REQ-COL-36)
   - 잡: 청크 항목은 날짜 하나(REQ-COL-29). 읽기는 `BackfillDates`, 처리는 날짜와 유형별로 마지막 페이지까지 조회, 쓰기는 `Disclosure.backfill` 후 `insertIfAbsent`. 이벤트 발행 경로를 쓰지 않는다 (REQ-COL-30)
   - 기간은 `JobParameters`의 `from`, `to`로 받는다. 잡 안에서 오늘을 계산하지 않는다 (REQ-STAT-30)
   - 호출 예산이 다 되거나 DART가 한도 초과(020)를 돌려주면 잡을 `STOPPED`로 끝낸다. 같은 파라미터로 다시 실행하면 끝난 날짜 다음부터 이어간다 (D3, D5)
   - 잡이 실패하거나 한도 초과로 멈추면 관리자 알림 (REQ-STAT-28)
   - 이미 실시간으로 수집된 공시는 `insertIfAbsent`가 건너뛰어 `COLLECTED` 상태를 덮어쓰지 않는다
5. **app.batch**: `@Import`로 persistence, DART, 텔레그램 설정을 등록한다. 수집 스케줄러는 등록하지 않는다(REQ-BASE-07)
6. **문서**: `requirements.md`의 REQ-COL-29, 30, 36 상태 갱신

범위 밖: REQ-BASE-49(BACKFILLED는 복구, 요약, 발송 대상이 아님)는 그 경로들이 아직 없어 검증할 수 없다. 각 경로를 만들 때 검증한다. `d0` 계산(REQ-STAT-03, 04)은 통계 단계에서 한다.

## 결정 필요
- [x] D1. 백필은 종목코드가 있고 `corp_cls`가 Y, K, E인 행을 저장하고 `corp_cls`를 컬럼으로 남긴다(C안, 사용자 결정 2026-11-24, REQ-COL-36). 확인 결과 DART 목록의 `corp_cls`는 조회 시점 값이다. 2021-02-15 거래소공시(상장사 대상) 326건 중 E이면서 종목코드가 있는 행이 43건이었고, 참존글로벌(158310), 금빛(045890)처럼 그날 상장사였다가 이후 상장폐지된 회사가 E로 나오고 종목코드는 남아 있었다. `corpCode.xml`은 상장폐지 회사의 종목코드도 지우지 않아 지금 상장 여부의 근거가 되지 못한다. 공시 당시 시장을 어디서 가져올지는 OQ-22로 남긴다
- [x] D2. 백필 범위는 `pblntf_ty` B(주요사항보고), D(지분공시), I(거래소공시)만. 대상 7개 유형과 오염 판정(REQ-STAT-11)용 중요 공시가 모두 이 안에 있고, 호출 수가 약 22,500회에서 약 6,250회로 준다(REQ-PRE-01)
- [x] D3. 실행마다 호출 예산(설정값 `backfill.call-budget`, 기본 8,000회)을 두고, 다 쓰면 잡을 `STOPPED`로 끝내 다음 실행에서 이어간다. 실시간 수집(하루 약 3,100~3,900회)과 합쳐도 한도(약 20,000회) 안이다
- [x] D4. 최근 날짜에서 과거로 적재한다. 중간에 멈춰도 최근 표본부터 쌓인다
- [x] D5. DART 한도 초과(020)를 받으면 잡을 `STOPPED`로 멈추고 관리자 알림, 같은 파라미터로 다시 실행하면 이어간다

## 검증

> 먼저 테스트 확인: 완료 (2026-11-24)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-COL-29 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/DisclosureTest.java` | `backfill`은 `BACKFILLED`, `first_seen_at` NULL, `stage_updated_at`은 Clock 시각, 재시도 0. 정정 접두가 있으면 정정. 보고서명 끝 공백 제거. 필수 값이 없으면 `INVALID_INPUT` |
| REQ-COL-29 | 단위 | 먼저 | `src/test/java/bayes/app/batch/backfill/BackfillDatesTest.java` | 양 끝 포함(하루짜리 기간은 1개), D4 순서, 월말과 윤년(2024-02-29) 경계, `from`이 `to`보다 하루 뒤면 `INVALID_INPUT` |
| REQ-PRE-01 | 단위 | 먼저 | `src/test/java/bayes/app/batch/backfill/CallBudgetTest.java` | 한도 3이면 세 번 true, 네 번째 false. 한도 1이면 한 번만 true. 한도 0 이하는 생성 시 `INVALID_INPUT` |
| REQ-COL-36 | 단위 | 먼저 | `src/test/java/bayes/app/batch/backfill/BackfillRowFilterTest.java` | 종목코드가 있는 Y, K, E는 저장. N은 종목코드가 있어도 제외. 종목코드가 없거나 공백뿐인 E는 제외. corp_cls가 없으면 제외 |
| REQ-COL-36 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/DisclosureTest.java` | `collect`와 `backfill` 모두 행의 `corp_cls`를 남긴다 |
| REQ-DB-07 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcDisclosureRepositoryIntegrationTest.java` | `corp_cls`가 저장되고, 상장 구분이 없는 행은 NULL이다. 마이그레이션 이력에 2.1이 성공으로 남는다 |
| REQ-COL-29 | 계약 | 나중 | `src/test/java/bayes/client/dart/DartDisclosureSourceContractTest.java` | 유형 조회는 `pblntf_ty`를 보내고, 기존 조회는 보내지 않는다 |
| REQ-COL-29 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/backfill/BackfillJobIntegrationTest.java` | WireMock 이틀치를 적재하면 `BACKFILLED`로 저장된다. 같은 파라미터로 다시 돌려도 행 수와 값이 같다. 실시간으로 이미 저장된 공시는 `COLLECTED` 그대로다 |
| REQ-COL-30 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/backfill/BackfillJobIntegrationTest.java` | 백필 중 `DisclosureCollectedEvent`가 발행되지 않는다 |
| REQ-PRE-01 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/backfill/BackfillJobIntegrationTest.java` | 예산이 다 되면 `STOPPED`, 다시 실행하면 남은 날짜부터 이어서 끝까지 적재한다 |
| REQ-STAT-28 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/backfill/BackfillJobIntegrationTest.java` | 020이면 `STOPPED`와 관리자 알림, 그 밖의 오류로 실패하면 `FAILED`와 관리자 알림(잡 이름, 스텝, 예외 요약) |
| REQ-BASE-07 | 통합 | 나중 | `src/integrationTest/java/bayes/app/batch/BatchApplicationIntegrationTest.java` | app-batch에 백필 잡이 등록되고, 수집 스케줄러는 여전히 없다 |

## Deviation Log
- 뼈대: `src/main/java/bayes/app/batch/backfill/BackfillDates.java`, `src/main/java/bayes/app/batch/backfill/CallBudget.java`, `src/main/java/bayes/app/batch/backfill/BackfillRowFilter.java`, `src/main/java/bayes/domain/disclosure/Disclosure.java`(`corpCls` 필드와 생성자 인자, `backfill`)
- 먼저 테스트가 정한 공개 API: `BackfillDates.between(LocalDate, LocalDate): List<LocalDate>`(static), `new CallBudget(int)`, `CallBudget.tryUse(): boolean`, `BackfillRowFilter.accepts(RawDisclosure): boolean`(static), `Disclosure.backfill(RawDisclosure, Clock)`, `Disclosure.getCorpCls()`
- `src/main/java/bayes/domain/disclosure/port/DisclosureArchive.java`: 공시 종류 조회를 `DisclosureSource`에 더하지 않고 별도 포트로 뒀다. `DartDisclosureSource`가 두 포트를 함께 구현한다 - 이유: `DisclosureSource`에 메서드를 더하면 #25에서 확인받은 `CollectRoundServiceTest`의 가짜 구현을 고쳐야 한다. 실시간 조회와 과거 조회의 역할도 다르다
- `src/main/java/bayes/client/dart/DartClientConfiguration.java`: 빈 반환 타입을 `DartDisclosureSource`로 바꿨다 - 이유: 한 빈이 `DisclosureSource`와 `DisclosureArchive`로 함께 주입되게 하려고
- `src/main/java/bayes/app/batch/backfill/BackfillTasklet.java`: 청크 지향 스텝(읽기, 처리, 쓰기) 대신 태스크릿 스텝으로 한 번 실행에 날짜 하나를 처리한다. 다음 날짜 위치는 스텝 실행 문맥에 남긴다 - 이유: 청크 지향 스텝은 처리 단계까지 한 트랜잭션이라 DART 호출이 DB 트랜잭션 안에 들어간다(REQ-BASE-44 위반). 태스크릿을 트랜잭션 관리자 없이 등록해 호출은 트랜잭션 밖에서, 저장은 건별로 한다. 날짜 하나가 커밋 단위라 REQ-COL-29의 일자 단위 청크는 그대로다
- `src/main/java/bayes/client/telegram/LoggingAdminAlert.java`: `app.server.config`에서 옮기고 app-server, app-batch가 `@Import`로 함께 쓴다 - 이유: 배치 앱도 provider=logging(로컬, 통합 테스트)에서 관리자 알림 빈이 필요하다. `ServerConfigurationBindingTest`(#34 나중 테스트)는 import 줄만 바꿨다
- `src/integrationTest/resources/application-test.yml`: `spring.batch.job.enabled=false` - 이유: 통합 테스트 컨텍스트가 뜰 때 백필 잡이 파라미터 없이 실행되지 않게 한다. 잡은 테스트가 직접 띄운다
- 리뷰 전 사용자 결정(2026-11-24): `spring.batch.job.enabled`를 기본 false로 두고 실행 명령이 `--spring.batch.job.enabled=true`와 잡 이름을 함께 준다. 이유: 잡이 하나뿐이면 잡 이름 없이 띄운 배치 앱이 백필을 파라미터 없이 실행했다. 통합 테스트 설정의 같은 값은 기본값과 겹쳐 지웠다
- 리뷰 전 사용자 결정(2026-11-24): `BackfillJobParametersValidator`로 `from`, `to`가 없거나 형식이 틀리거나 from이 to보다 뒤면 실행 기록 없이 `InvalidJobParametersException`으로 거절한다. 이유: 전에는 `NullPointerException`으로 잡이 실패했다. 이 경우 잡이 시작되지 않아 관리자 알림은 가지 않고, 실행 명령의 오류로 드러난다
- 리뷰 M1(logic), M1(security), 사용자 결정 2026-11-24: `BackfillJobParametersValidator`가 주입한 `Clock`으로 `to`는 오늘-2일까지, 기간은 최대 6년으로 제한한다. 이유: 백필이 실시간 수집보다 먼저 같은 공시를 넣으면 실시간 수집이 "이미 있음"을 받아 알림 이벤트가 빠지고(REQ-COL-30, 33), 범위 제한이 없으면 운영 실수로 수백만 일짜리 날짜 목록과 미래 날짜 호출이 생긴다. 오늘 날짜는 입력을 거절하는 데만 쓰고 적재 기간은 파라미터로만 정한다(REQ-STAT-30)
- 리뷰 L2(logic): 저장하지 못한 행 수를 스텝 실행 문맥(`backfill.skipped`, 실행마다 0부터)에 세고, 잡이 끝날 때 0보다 크면 관리자 WARN 알림 한 번
- 리뷰 L1(security): 건너뛴 행 로그의 접수번호는 14자리 숫자일 때만 남기고 아니면 `invalid`
- 리뷰 L2(security): 실행 안내 주석에 key=value 인자는 from, to만 쓰고 시크릿은 환경변수로만 주입한다고 적었다
- 리뷰 L3(logic): OQ-22 배경에 상장 전 공시도 지금 구분(Y, K)으로 저장된다는 점을 더했다
