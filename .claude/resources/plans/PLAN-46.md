# [PLAN-46] 일별 시세 적재와 5년 백필

> 이슈: #46 / 브랜치: feat/46-daily-price-load
> 요구사항: REQ-DB-03, REQ-DB-05, REQ-DB-10, REQ-DB-11, REQ-DB-12, REQ-COL-27, REQ-COL-28, REQ-DATA-07, REQ-DATA-08, REQ-DATA-11, REQ-DATA-12, REQ-STAT-26, REQ-STAT-28, REQ-STAT-29, REQ-STAT-30, REQ-STAT-31, REQ-STAT-34, REQ-STAT-38

## 목표
게이트 1(통계 검증)에 필요한 일별 시세, 지수, 거래일 캘린더, 종목 마스터를 KRX Open API에서 적재한다.
#44의 `MarketDataSource`를 배치 앱에 연결하고, V3 스키마와 매일 적재, 과거 백필, 연 파티션 배치를 만든다.

## 선행 조건
- (PR 전) KRX 당일분 제공 시각 측정. 사용자가 평일 하루 `research/krx/krx_probe.py watch`를 00:00~10:00, 10분 간격으로 돌린다(PLAN-44 D4).
  구현을 막지는 않는다. 실행 시각은 배포 cron 값이라, 측정 결과와 정한 시각을 REQ-STAT-26 행과 잡 실행 주석에 남긴다

## 영향 범위
- 신규: `src/main/resources/db/migration/V3__price.sql` - `stock_master`, `daily_price`(연 파티션 2020~2027 + DEFAULT), `market_index`, 파티션 생성 함수
- 신규: `src/main/java/bayes/domain/market/port/{DailyPriceRepository, MarketIndexRepository, StockMasterRepository, TradingCalendar}.java` - 저장, 조회 포트
- 신규: `src/main/java/bayes/persistence/{JdbcDailyPriceRepository, JdbcMarketIndexRepository, JdbcStockMasterRepository}.java`와 `sql/` 상수
- 신규: `src/main/java/bayes/app/batch/price/` - 가격 적재 태스크릿, `dailyPriceJob`, `priceBackfillJob`, 파라미터 검증, 알림 리스너
- 신규: `src/main/java/bayes/app/batch/master/` - `stockMasterJob`
- 신규: `src/main/java/bayes/app/batch/partition/` - `dailyPricePartitionJob`
- 수정: `src/main/java/bayes/app/batch/BatchApplication.java` - `KrxClientConfiguration` import (REQ-DATA-11 앱 연결)
- 수정: `.claude/spec/requirements.md` - STAT-26 측정 결과와 실행 시각, 결정에 따른 DB-05, DATA-07 문구

## 구현 계획
> 의존 방향 순서. 먼저 쓸 테스트가 부르는 공개 API만 시그니처까지.

1. **migration**: `V3__price.sql` (REQ-DB-03)
   - `stock_master`: stock_code char(6) PK, corp_code char(8) UNIQUE(D1에 따라 NULL 허용), name, market CHECK(KOSPI, KOSDAQ), listed boolean, listed_shares bigint, updated_at. 이름 앞부분 검색 인덱스 `name varchar_pattern_ops` (REQ-DB-05, REQ-DATA-08)
   - `daily_price`: (stock_code, trade_date) PK, market CHECK, close numeric(14,2), change numeric(14,2), volume bigint. `PARTITION BY RANGE (trade_date)`, 2020~2027 연 파티션 + DEFAULT. `stock_master` 외래키는 두지 않는다(폐지 종목 행, 적재 순서) (REQ-DB-10, REQ-DB-11)
   - `market_index`: (index_code CHECK(KOSPI, KOSDAQ), trade_date) PK, close numeric(10,2) (REQ-DB-12)
   - 함수 `create_daily_price_partition(year int)`: `format('%I')`로 이름을 만들고 `IF NOT EXISTS`. 앱 코드에서 SQL 문자열을 이어 붙이지 않으려고 DB 함수에 둔다
2. **domain**: 포트 (REQ-DATA-07, REQ-DATA-08)
   - `DailyPriceRepository.upsertAll(List<DailyQuote>)`, `MarketIndexRepository.upsert(IndexQuote)`, `StockMasterRepository.upsertListed(List<ListedStock>, LocalDate baseDate)`(D2에 따라 빠진 종목을 listed=false)
   - `TradingCalendar.tradingDaysBetween(LocalDate from, LocalDate to): List<LocalDate>` - 코스피 지수 행이 있는 날(D3). 구현은 통계 이슈가 쓴다. 이 이슈는 조회와 저장소 테스트까지
3. **persistence**: JDBC 구현. `INSERT ... ON CONFLICT DO UPDATE`, `batchUpdate`를 청크 크기(설정값)로 나눠 실행 (REQ-STAT-29, REQ-STAT-31)
4. **batch/price**: 가격 적재 (REQ-STAT-26, REQ-STAT-30, REQ-STAT-34, REQ-STAT-38, REQ-DATA-12)
   - `PriceLoadTasklet`: `BackfillTasklet`(#39)과 같은 구조. 한 번 실행에 날짜 하나, 다음 위치는 스텝 실행 문맥, 호출은 트랜잭션 밖. 날짜마다 지수(코스피, 코스닥) → 코스피 지수가 비면 비거래일로 보고 종목 호출을 건너뜀 → 종목(유가, 코스닥) 저장. 상장폐지 종목은 그날 응답에 있으면 그대로 들어간다
   - KRX 하루 상한(`EXTERNAL_RATE_LIMITED`, 재시도 불가)이면 `STOPPED`와 관리자 알림. 같은 파라미터로 다시 돌리면 멈춘 날짜부터 이어간다
   - `PriceLoadDates.window(LocalDate date, int weekdays): List<LocalDate>` - `date`를 끝으로 한 최근 평일 N개, 오름차순 (D5)
   - `PriceBackfillJobParametersValidator(Clock)`: from, to 필수. from ≥ 2010-01-04, from ≤ to, to < 오늘(KST)
   - `DailyPriceJobParametersValidator(Clock)`: date 필수, date < 오늘(KST)
   - 잡 끝에 형식 오류로 건너뛴 행 수(`FetchResult.skippedCodes`)를 한 번 알리고, 실패하면 잡 이름, 스텝, 예외 요약을 알린다 (REQ-STAT-28)
5. **batch/master**: `stockMasterJob(date)` - 유가, 코스닥 종목기본정보로 upsert (REQ-COL-27, REQ-COL-28. corp_code는 D1)
6. **batch/partition**: `dailyPricePartitionJob(year)` - `PartitionJobParametersValidator(Clock)`: year 필수, year ≥ 올해(KST). 12월 cron이 다음 해를 넘긴다 (REQ-DB-11)
7. **app**: `BatchApplication`에 `KrxClientConfiguration` import. 잡 실행 명령 주석(시크릿은 인자로 넘기지 않음, #39와 같게)

## 결정 필요
> 2026-11-26 사용자 결정: D1~D5 모두 추천안
- [x] D1. `stock_master.corp_code` 출처 (REQ-COL-26은 DART `corpCode.xml`) - A. 이 이슈는 KRX 기준으로 적재하고 corp_code는 NULL 허용, `corpCode.xml` 매핑은 후속 이슈 / B. 이 이슈에 DART `corpCode.xml`(zip) client와 매핑까지 포함. 추천 A: 게이트 1 통계는 `disclosure.stock_code`와 `daily_price`를 바로 잇기 때문에 corp_code가 필요 없다. B는 DART client 확장과 XML 파싱이 더해져 이슈가 커진다
- [x] D2. 상장폐지 종목의 마스터 행 - A. 마스터는 그날 종목기본정보 기준이고, 목록에서 빠진 기존 종목은 listed=false. 폐지 종목 시세는 `daily_price`에만 있다 / B. 백필에서 본 모든 종목을 마스터에 넣음(listed=false, listed_shares NULL). 추천 A: REQ-DATA-12는 `daily_price`로 충족되고, 공시 당시 시장도 `daily_price.market`을 쓴다(REQ-STAT-40). B는 일별매매정보에 없는 상장일과 상장주식수를 비워 둬야 한다
- [x] D3. 거래일 캘린더 저장 - A. 별도 테이블 없이 `market_index`의 코스피 행을 조회 / B. `trading_day` 테이블을 두고 적재 마지막 단계에서 채움. 추천 A: 출처가 하나라 어긋날 일이 없다. STAT-26의 "캘린더" 단계는 지수 적재로 갈음한다고 적는다
- [x] D4. 가격 백필 시작일 - A. 2020-10-01부터(공시 백필 시작 2021-11-24의 D−250 거래일 앞, 여유 포함) / B. 공시와 같은 5년(2021-11-24부터). 추천 A: 추정 구간이 D−250~D−30(REQ-STAT-07)이라 B면 첫 1년 공시가 관측치 120일 미만으로 시장조정모형에 몰린다. 호출 수는 약 6.2년 × 248일 × 4건 ≈ 6,150건으로 하루 상한 9,000 안이다
- [x] D5. dailyPriceJob이 적재할 날짜 - A. `date` 하루만 / B. `date`를 끝으로 최근 평일 N개(설정값, 기본 5)를 다시 적재 / C. 마지막 적재일 다음부터 `date`까지 이어서 적재. 추천 B: upsert라 결과가 같고(REQ-STAT-29), 서버 장애나 당일분 미제공으로 빠진 날을 다음 실행이 메운다. 하루 최대 20건 호출이다. C는 `market_index`가 비었을 때 범위 상한이 따로 필요하다

## 검증

> 먼저 테스트 확인: 완료 (2026-11-26)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-26 | 단위 | 먼저 | `src/test/java/bayes/app/batch/price/PriceLoadDatesTest.java` | 평일 date, N=5면 그 주 월~금. 월요일 date면 앞 주 화~금과 그날. 토요일 date면 그 주 월~금. N=1이면 date가 평일일 때 date만. N=0, 음수는 거절 |
| REQ-STAT-30 | 단위 | 먼저 | `src/test/java/bayes/app/batch/price/PriceBackfillJobParametersValidatorTest.java` | from 2010-01-04 허용, 2010-01-03 거절. to 어제 허용, 오늘 거절. from > to 거절. 누락, 형식 오류 거절 |
| REQ-STAT-30 | 단위 | 먼저 | `src/test/java/bayes/app/batch/price/DailyPriceJobParametersValidatorTest.java` | date 어제 허용, 오늘 거절(KST 자정 경계 양쪽). 누락, 형식 오류 거절 |
| REQ-DB-11 | 단위 | 먼저 | `src/test/java/bayes/app/batch/partition/PartitionJobParametersValidatorTest.java` | 올해, 내년 허용. 작년 거절(KST 1월 1일 경계). 누락, 숫자 아님 거절 |
| REQ-DB-05, REQ-DB-10, REQ-DB-12 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/V3SchemaIntegrationTest.java` | CHECK에 KONEX 거절, 2020~2027 파티션과 DEFAULT 존재, 2019 행은 DEFAULT로 |
| REQ-STAT-29, REQ-STAT-31 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcDailyPriceRepositoryIntegrationTest.java` | 같은 행 두 번 upsert하면 행 수와 값이 같다. 값이 바뀌면 갱신. 청크 크기보다 많은 행 |
| REQ-DATA-07 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcMarketIndexRepositoryIntegrationTest.java` | upsert 멱등, `tradingDaysBetween`은 코스피 행이 있는 날만 오름차순(코스닥만 있는 날은 빠짐) |
| REQ-DATA-08, REQ-COL-27 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcStockMasterRepositoryIntegrationTest.java` | upsert로 이름, 시장, 상장주식수 갱신. 목록에서 빠진 종목은 listed=false(D2) |
| REQ-DB-11 | 저장소 | 나중 | `src/integrationTest/java/bayes/app/batch/partition/PartitionJobIntegrationTest.java` | 2028 파티션 생성, 같은 연도로 다시 실행해도 성공 |
| REQ-STAT-26, REQ-STAT-29 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/price/DailyPriceJobIntegrationTest.java` | WireMock 녹화 응답으로 지수 → 종목 순 호출, 비거래일은 종목 호출 없음, 같은 날짜로 다시 실행해도 행과 값이 같다, KONEX 없음 |
| REQ-STAT-34, REQ-STAT-38 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/price/PriceBackfillJobIntegrationTest.java` | 하루 상한에 걸리면 `STOPPED`와 알림, 같은 파라미터로 다시 실행하면 남은 날짜부터 끝까지 |
| REQ-DATA-12 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/price/PriceBackfillJobIntegrationTest.java` | 폐지 전 날짜 응답에 있던 종목(녹화 응답의 이화전기 024810)이 `daily_price`에 들어간다 |
| REQ-STAT-28 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/price/DailyPriceJobIntegrationTest.java` | 형식 오류 행은 건너뛰고 잡 끝에 수를 한 번 알림, 실패하면 잡 이름, 스텝, 예외 요약 알림 |
| REQ-COL-28 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/master/StockMasterJobIntegrationTest.java` | 유가, 코스닥 종목기본정보로 upsert, 다시 실행해도 같다 |
| REQ-DATA-11 | 통합 | 나중 | `src/integrationTest/java/bayes/app/batch/BatchApplicationIntegrationTest.java` | 배치 앱에 `MarketDataSource`와 새 잡 4개가 등록된다 |
| REQ-STAT-26 | 수동 | - | 추적표 STAT-26 행 | `watch` 측정 결과(날짜, 처음 행이 생긴 시각)와 정한 실행 시각 |

## Deviation Log
- 뼈대: `src/main/java/bayes/app/batch/price/PriceLoadDates.java`, `src/main/java/bayes/app/batch/price/PriceBackfillJobParametersValidator.java`, `src/main/java/bayes/app/batch/price/DailyPriceJobParametersValidator.java`, `src/main/java/bayes/app/batch/partition/PartitionJobParametersValidator.java`
- 먼저 테스트가 정한 공개 API: `PriceLoadDates.window(LocalDate, int): List<LocalDate>`(static, 1 미만이면 `BayesException(INVALID_INPUT)`), 세 검증기 모두 `new X(Clock)`와 `validate(JobParameters)`. 파라미터 키는 문자열 `from`, `to`, `date`, `year`
- `src/main/java/bayes/domain/market/port/StockMasterRepository.java`: `upsertListed(List, LocalDate)` 대신 `replaceListed(List<ListedStock>)` - 이유: 빠진 종목은 넘긴 목록에 없는 종목으로 판정해 기준일이 필요 없다. upsert와 폐지 표시를 한 트랜잭션으로 묶고 빈 목록은 받지 않는다
- `src/main/java/bayes/app/batch/price/PriceLoadTasklet.java`: 지수는 먼저 조회하되 저장은 종목 다음에 한다 - 이유: 캘린더가 지수 행이라(D3) STAT-26의 "지수 → 전 종목 → 캘린더"를 지키려면 거래일로 보이기 전에 종목 시세가 있어야 한다. 코스피 지수가 비면 비거래일로 보고 종목 호출 2건을 아낀다
- `src/main/java/bayes/app/batch/master/StockMasterTasklet.java`: 한 시장이라도 종목기본정보가 비면 마스터를 바꾸지 않고 경고 알림 - 이유: 빈 응답(비거래일, 제공 전)을 그대로 반영하면 전 종목이 listed=false가 된다
- `src/main/java/bayes/app/batch/config/BatchJobAlertListener.java`: 새 잡 4개가 함께 쓰는 알림 리스너. `BackfillJobAlertListener`(#39)는 건드리지 않았다
- `src/main/java/bayes/app/batch/price/PriceJobConfig.java` 등: dailyPriceJob, stockMasterJob, dailyPricePartitionJob에 `RunIdIncrementer` - 이유: 같은 date로 다시 돌려도 새 인스턴스로 실행되게(REQ-STAT-29). priceBackfillJob은 같은 파라미터로 이어가야 해서 두지 않았다
- `src/main/java/bayes/app/batch/master/StockMasterJobConfig.java`: 기준일 검증에 `DailyPriceJobParametersValidator`를 같이 쓴다 - 이유: 규칙(date 필수, 어제까지)이 같다
- `src/integrationTest/resources/application-test.yml`: `client.krx.api-key` 가짜 값 - 이유: 배치 앱이 KRX client를 import해 기동 검증이 키를 요구한다
- 나중 테스트에서 고칠 것: `BatchApplicationIntegrationTest`(#39)의 `containsOnlyKeys(BackfillJobConfig.JOB_NAME)`는 잡 4개가 늘어 깨진다. REQ-DATA-11 행으로 바꾼다
- 나중 테스트 중 수정(2026-11-26, 사용자 승인): dailyPriceJob, stockMasterJob, dailyPricePartitionJob의 `RunIdIncrementer` 제거 - 이유: Spring Batch 6 `SimpleJobOperator.start(Job, JobParameters)`는 incrementer가 있는 잡의 실행 인자를 버리고 `startNextInstance`로 띄워, `date`, `year`가 사라져 세 잡이 모두 거절됐다(Boot 실행기도 같은 경로). 같은 date로 다시 돌릴 때는 `run={아무 값}`을 더 준다
- 녹화 응답 추가: `src/test/resources/krx/`에 코스닥 20250102 일별매매정보와 종목기본정보, 2025-09-09/10 유가 시세와 지수. `krx_probe.py record`로 받았다(KRX 호출 8건)
- 기존 테스트 조정: `BackfillJobIntegrationTest`(#39) `Job` 주입에 `@Qualifier`(잡이 5개라 타입만으로 고를 수 없다), `JdbcDisclosureRepositoryIntegrationTest`(#25)의 마이그레이션 이력 검사를 `containsExactly` → `startsWith`(V3 추가), `BatchApplicationIntegrationTest`(#39)의 잡 목록을 5개로
- 거래일 캘린더(`TradingCalendar`)는 저장소 테스트까지다. 쓰는 곳은 통계 이슈다
- 리뷰 반영(2026-11-26, logic L1): `PriceLoadTasklet` - 코스닥 지수나 한 시장 종목이 비면 받은 시세만 쓰고 지수(캘린더)는 쓰지 않은 채 경고한다. 거래일로 보이는 날에는 두 지수와 두 시장 시세가 모두 있다. 다음 실행(D5 재적재)이 다시 채운다
- 리뷰 반영(logic L2): `StockMasterTasklet` - 형식 오류로 건너뛴 행이 있으면 폐지 표시 없이 갱신만 하고 경고한다(`StockMasterRepository.upsertListed` 추가). 건너뛴 행은 응답에 있던 종목이라 폐지로 볼 수 없다
- 리뷰 반영(logic L3): `StockMasterJobConfig` 실행 주석에 전 평일 전용과 오래된 date의 영향을 적었다
- 리뷰 참고(security, 반영 안 함): 파티션 잡 year 상한 없음. 9999는 DB 오류로 실패하고 실패 알림이 간다
