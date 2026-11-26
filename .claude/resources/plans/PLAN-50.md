# [PLAN-50] 공시 이벤트 수익률과 유형별 통계 배치

> 이슈: #50 / 브랜치: feat/50-event-return-type-stat
> 요구사항: REQ-DATA-04, REQ-STAT-01 ~ 04, 06 ~ 22, 27, 31, 35, 37, 39, 40, REQ-DB-09(d0 인덱스만), REQ-DB-13, REQ-DB-14

## 목표
적재한 일봉, 지수(#46)와 1차 유형(#48)으로 공시마다 D0와 CAR를 계산해 `event_return`에 쌓고, 유형별 통계를 `type_stat`에 집계한다. 게이트 1 판정(부호, 표본 수, 제외 사유 리포트)의 재료다.

## 영향 범위
- 신규: `src/main/resources/db/migration/V5__stats.sql` - `event_return`, `type_stat`, d0 인덱스
- 신규: `src/main/java/bayes/domain/stats/` - D0, 일별 수익률, 시장모형, CAR, 오염 판정(순수 계산)과 포트
- 신규: `src/main/java/bayes/persistence/{JdbcEventReturnRepository, JdbcTypeStatRepository, JdbcPriceHistory}.java`, `sql/StatsSql.java`
- 신규: `src/main/java/bayes/app/batch/stats/` - `eventReturnJob`, `typeStatJob`, 잡 순서(D6)
- 수정: `BatchApplicationIntegrationTest` 잡 목록, `requirements.md` 상태와 결정 반영, `open-questions.md` OQ-11

## 구현 계획
1. **migration**: `V5__stats.sql` (REQ-DB-13, REQ-DB-14, REQ-DB-09)
   - `event_return`: rcept_no PK FK, d0, market, model(MARKET_MODEL, MARKET_ADJ), car_0_0, car_0_1, car_0_5, car_0_20, excluded_reason, complete, computed_at. D1에 따라 car_m1_0, car_m1_1, car_m1_5, car_m1_20, D3에 따라 excluded_reason에 DUPLICATE
   - `type_stat`: REQ-DB-14 그대로. sub_type은 상세 파서 전이라 '-'만 쓴다
   - `disclosure` 인덱스 (stock_code, d0 DESC), (type_code, sub_type, d0)
2. **domain/stats**: 순수 계산. 공식마다 출처 주석
   - `TradingDays` - 오름차순 거래일 목록. 앞뒤 n번째 거래일, 위치 차이
   - `EventDay.resolve(Instant firstSeenAt, LocalDate rceptDt, TradingDays days): Optional<LocalDate>` - D0. 달력이 아직 그 날까지 없으면 empty (REQ-STAT-02, 03, 04)
   - `DailyReturns.of(List<PriceBar> bars, TradingDays days): Map<LocalDate, Double>` - `종가 / (종가 - 전일대비) - 1`. 기준가가 다시 정해진 날은 값이 없다 (REQ-STAT-37, 39)
   - `MarketModel.fit(...)` - D-250 ~ D-30 OLS. 유효 관측치 120 미만이면 시장조정 (REQ-STAT-07, 08, 13)
   - `Contamination.isContaminated(LocalDate d0, List<LocalDate> otherImportantD0s, TradingDays days): boolean` - D-5 ~ D+20 (REQ-STAT-11). 상대 공시의 날짜는 그 공시의 D0로 본다
   - `EventReturnCalculator.calculate(EventInput input): EventReturn` - D0 시장의 지수로 AR, 창별 CAR, 정지일, 빠진 행이면 그 창 null, 제외 사유, complete (REQ-STAT-06, 09, 10, 14, 40)
   - 포트: `PriceHistory`(종목 일봉 구간, 지수 일봉 전체), `EventReturnRepository`(대상 키셋 조회, d0 확정, upsert), `TypeStatRepository`(집계 upsert)
3. **persistence**: JDBC 구현 (REQ-STAT-12, 15 ~ 22, 31)
   - d0 확정: 종목코드가 있는 공시의 d0를 달력으로 한 번에 갱신(SQL)
   - 대상: 7종, 정정 아님(D2), d0 ≤ 기준일, event_return이 없거나 complete=false. 접수번호 키셋
   - 집계: SQL 한 쿼리. `percentile_cont`로 1% 윈저라이즈한 평균, 원값 중앙값, 승률(CAR > 0), 표준편차, t값, 표본 수, D0 최소, 최대, visible = 표본 30 이상. market에 ALL. CONTAMINATED와 제외 사유가 있는 행은 뺀다. 집계 대상은 D4
4. **app/batch/stats**: (REQ-STAT-04, 27, 31)
   - `eventReturnJob date=`: d0 확정 스텝 → 청크 계산 스텝(청크 크기 설정값, 지수는 전체를 한 번 읽고 종목 일봉은 청크의 종목만 구간 조회). `recompute=true`면 complete 행도 다시 계산(계산 로직을 바꾼 뒤)
   - `typeStatJob date=`: 집계 한 번
   - 잡 순서는 D6: `dailyStatJob` = `dailyPriceStep` → `eventReturnStep` → `typeStatStep`. 단독 `eventReturnJob`, `typeStatJob`은 백필, 재계산용
   - 실패 알림은 기존 `BatchJobAlertListener`

### 범위 밖
- Redis 통계 조회, 시장별 표본 부족 시 ALL 대체, 캐시 무효화(REQ-STAT-23 ~ 25): 조회 경로 이슈
- research 교차검증(REQ-STAT-36): 이 이슈 결과로 별도 이슈. 계산 로직이 정해져야 같은 표본을 독립 계산할 수 있다
- 세부 유형별 집계: 상세 파서 이슈. 지금은 sub_type '-'만

## 결정 필요
> 2026-11-27 사용자 결정: D1 ~ D6 모두 추천안
> 로컬 DB(2026-11-27): 공시 432,196건 전부 백필(수집 시각 없음), 2021-11-24 ~ 2026-11-25. 지수 달력 2020-10-05 ~ 2026-11-25

- [x] D1. 백필 공시의 D0 (OQ-11) - (1) 다음 거래일 유지 + 한계 문서화 / (2) 백필은 CAR(-1, +k) / **(3) D0는 REQ-STAT-03대로 두고 `event_return`에 CAR(-1, +k)도 함께 저장. `type_stat`은 REQ 창으로만 집계하고 비교는 게이트 1에서 쿼리로 본다**. 지금 표본이 전부 백필이라 이 결정이 결과 전체를 좌우한다
- [x] D2. 정정 공시 - 표본 대상은 정정 아닌 공시로 한다. 오염 판정에 정정을 - A. 넣는다(REQ 문구 그대로) / **B. 뺀다**. 대략 계산(달력일 -7 ~ +28): 유상증자 표본 2,358건 중 정정 포함 오염 1,631, 정정 제외 909. 공급계약 8,260 중 5,334 / 3,945. 정정을 넣으면 정정이 따라붙는 사건(대부분의 증자, CB)이 체계적으로 빠져 표본이 치우친다. 정정은 새 사건이 아니라 같은 사건의 조건 변경이다
- [x] D3. 같은 종목, 같은 유형, 같은 D0 공시가 여럿 (대량보유는 보고자가 여럿이라 흔하다) - A. 각각 표본 / **B. 접수번호가 가장 앞선 하나만 표본, 나머지는 DUPLICATE로 제외**. 같은 주가 반응이 여러 번 세어지면 평균과 t값이 부풀려진다. B면 REQ-STAT-14 사유 목록에 DUPLICATE를 더한다
- [x] D4. 집계 대상 - **A. complete(D+20까지 달력이 찬 사건)만** / B. 창마다 값이 있는 사건 전부. 오염 판정이 D+20까지 봐야 끝나므로, B면 나중에 오염으로 바뀔 사건이 짧은 창에 먼저 들어간다. A면 최근 한 달 사건이 늦게 들어가지만 5년 통계에는 영향이 작다
- [x] D5. 명세가 정하지 않은 결측 - **A. 계산 창 안의 거래일에 종목 행이 없으면(창 도중 폐지 등) 그 창만 null(정지일과 같게). NO_ESTIMATION은 달력이 D-250까지 닿지 않을 때(수집 시작 전)만, 상장이 짧아 관측치가 적은 종목은 시장조정** / B. 창 안 결측은 사건 전체를 NO_PRICE로 제외
- [x] D6. 잡 순서(REQ-STAT-27) - **A. `dailyStatJob` 하나에 기존 `dailyPriceStep` → `eventReturnStep` → `typeStatStep`. 스텝이 실패하면 뒤 스텝이 돌지 않고, 같은 파라미터로 다시 돌리면 실패한 스텝부터 이어간다. `eventReturnJob`, `typeStatJob`은 백필, 재계산용으로 따로 둔다** / B. 잡 셋을 cron에서 `&&`로 잇고 실패 시 종료 코드를 0이 아니게(`BatchApplication.main` 수정). A는 순서가 테스트로 검증되고 B는 cron 스크립트(아직 레포에 없다)에 기대야 한다. A면 REQ-STAT-27 문구를 바꾼다

## 검증

> 먼저 테스트 확인: 완료 (2026-11-27)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-02, 03, 04 | 단위 | 먼저 | `src/test/java/bayes/domain/stats/EventDayTest.java` | 거래일 15:29 수집은 그날, 15:30은 다음 거래일. 비거래일 수집은 다음 거래일. 백필은 rcept_dt가 거래일이든 휴일이든 다음 거래일. 달력이 그 날까지 없으면 empty |
| REQ-STAT-37, 39 | 단위 | 먼저 | `src/test/java/bayes/domain/stats/DailyReturnsTest.java` | `종가 / (종가 - 전일대비) - 1`. 직전 거래일 행이 없으면(상장 첫날) 없음. 기준가 ≠ 직전 종가이고 직전 거래량 0이면 없음. 기준가 ≠ 직전 종가여도 직전 거래량이 있으면(권리락 이론가) 값. 기준가 = 직전 종가이고 직전 거래량 0이면 값 |
| REQ-STAT-07, 08, 13 | 단위 | 먼저 | `src/test/java/bayes/domain/stats/MarketModelTest.java` | 알려진 직선에서 α, β 복원. 관측치 120이면 MARKET_MODEL, 119면 MARKET_ADJ. D-250, D-30은 들어가고 D-251, D-29는 안 들어간다. D0 뒤 값을 바꿔도 α, β가 같다 |
| REQ-STAT-11, 14 (D2, D3) | 단위 | 먼저 | `src/test/java/bayes/domain/stats/EventScreeningTest.java` | 다른 중요 공시 D-5, D+20이면 오염, D-6, D+21이면 아님. 같은 날이면 오염. 자기 자신은 무시. 정정 공시, 중요 공시가 아닌 대량보유와 기타는 오염이 아니다. 같은 유형, 같은 D0의 중복끼리는 오염이 아니다. 중복은 같은 유형, 같은 D0에 접수번호가 앞선 정정 아닌 공시가 있을 때 |
| REQ-STAT-06, 09, 10, 14, 40 (D1, D5) | 단위 | 먼저 | `src/test/java/bayes/domain/stats/EventReturnCalculatorTest.java` | 창 0, 1, 5, 20의 CAR가 AR 합. D+3 정지일이면 CAR(0,5), (0,20)만 null. D0 행이 없으면 NO_PRICE. 추정 구간 중 코스닥→유가 이전 종목은 전 구간 코스피 지수. 오염이면 CONTAMINATED. D+20이 달력에 없으면 complete=false, 있으면 true. CAR(-1, +k)는 D-1을 더한다. 창 도중 행이 없으면 그 창만 null. 상장이 짧으면 시장조정. 달력이 D-249부터면 NO_ESTIMATION, D-250부터면 아님. 중복이면 DUPLICATE |
| REQ-DB-13, 14, 09 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/V5SchemaIntegrationTest.java` | CHECK 밖 model, excluded_reason, market, win 거절. 없는 rcept_no FK 거절. 인덱스 존재 |
| REQ-STAT-04, 31 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcEventReturnRepositoryIntegrationTest.java` | d0 확정 SQL이 단위 테스트와 같은 규칙. 대상 키셋이 청크 경계에서 빠지거나 겹치지 않고 정정, OTHER, complete 행은 빠진다. upsert 두 번에 같은 값 |
| REQ-STAT-12, 15 ~ 22 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcTypeStatRepositoryIntegrationTest.java` | 100건에서 상, 하위 극단값이 1% 분위로 깎인 평균. 중앙값은 원값. CAR 0은 승에 들지 않는다. t값, period. 표본 29면 visible=false, 30이면 true. ALL = KOSPI + KOSDAQ. 제외 행과 (D4) 미완 행은 빠진다. 두 번 돌려도 같다 |
| REQ-STAT-04, 14, 31, 35 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/EventReturnJobIntegrationTest.java` | 청크보다 많은 공시 계산, 같은 date 재실행 시 같은 행과 값. 제외 사유가 남는다. recompute. 무상증자 권리락일(녹화 KRX 응답) 수익률이 -30% 이하가 아니다 |
| REQ-STAT-22 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/TypeStatJobIntegrationTest.java` | 집계 후 행 수와 값, 재실행 동일 |
| REQ-STAT-27 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/DailyStatJobIntegrationTest.java` | (D6 결과) 가격 스텝이 실패하면 뒤 스텝이 돌지 않는다. 다시 돌리면 실패한 스텝부터 |
| REQ-DB-03 | 통합 | 나중 | `src/integrationTest/java/bayes/app/batch/BatchApplicationIntegrationTest.java` | 잡 목록에 새 잡 추가 |
| REQ-DATA-04, REQ-STAT-35 | 수동 | 나중 | 로컬 백필 DB | 전체 실행 후 유형별 표본 수, 제외 사유별 건수, 무상증자 권리락일 -30% 이하 수익률 0건을 Deviation Log에 남긴다 |

## Deviation Log
- 뼈대: `src/main/java/bayes/domain/stats/{TradingDays, EventDay, DailyReturns, MarketModel, EventScreening, EventReturnCalculator}.java`(메서드가 `UnsupportedOperationException`). `TradingDays.of`는 목록만 담는다. 값만 있는 `PriceBar`, `EventCandidate`, `EventInput`, `EventReturn`, `Cars`, `EventModel`, `ExcludedReason`은 그대로 둔다
- 오염과 중복 판정을 `Contamination` 대신 `EventScreening`(contaminated, duplicate) 하나에 두고, 테스트 파일도 `EventScreeningTest`로 바꿨다 - 이유: D3 중복 판정이 같은 입력(같은 종목 공시 목록)을 쓰고, 같은 유형과 같은 D0의 중복은 오염에서도 빼야 한다
- 먼저 테스트가 정한 것
  - 정지일(거래량 0)에는 일별 수익률이 없다. 계산 창은 창 안 거래일 중 하루라도 수익률이 없으면 null이라, 정지일, 빠진 행, 기준가가 다시 정해진 날을 같은 규칙으로 처리한다(REQ-STAT-10, 39). 추정 구간의 유효 관측치는 종목과 지수 수익률이 모두 있는 날이다
  - 달력(`TradingDays`)이 기준이다. 달력 밖 날짜의 시세는 쓰지 않고, D+20이 달력에 있어야 complete다
  - 제외 사유가 여럿이면 NO_PRICE, NO_ESTIMATION → DUPLICATE → CONTAMINATED 순서로 하나만 남긴다. NO_PRICE, NO_ESTIMATION이면 CAR가 모두 null이다. DUPLICATE, CONTAMINATED 행의 CAR는 테스트로 정하지 않았다(집계에서 빠진다)
  - 중복은 중요 여부와 상관없이 같은 유형에 적용한다(대량보유 포함)
- 구현(2026-11-27)
  - `src/main/java/bayes/domain/stats/{EventDayRow, EventTarget, TypeStatRule}.java`, `DailyReturns.ofIndex`: 저장소와 잡이 주고받는 값, 집계 기준 상수(표본 하한 30, 윈저라이즈 1%, sub_type '-'), 지수 수익률
  - `TypeStatRepository.aggregate(baseDate)`: 집계를 SQL 한 쿼리로 하므로 기준 상수는 `TypeStatRule`에 두고 저장소가 파라미터로 넘긴다
  - `V5__stats.sql`: event_return에 computed_at을 두지 않았다 - 이유: 같은 기준일 재실행 결과가 행과 값까지 같아야 한다(REQ-STAT-29)
  - type_stat 집계: 이번 집계에 없는 키(표본이 사라진 유형, 창)의 행은 같은 문장에서 지운다. std_car와 t_stat은 윈저라이즈한 값으로 계산한다(mean_car와 같은 표본). 표본 1건이면 std_car, t_stat은 NULL
  - D0 확정은 SQL이 아니라 `EventDayTasklet`이 `EventDay`로 한다 - 이유: 규칙을 한 곳(먼저 테스트로 검증한 코드)에만 둔다. D0가 없거나 접수일이 기준일에서 `stats-batch.d0-recheck-days`(45일) 안이면 다시 계산한다. 늦게 채워진 거래일(가격 적재가 그날을 미완으로 남긴 경우)을 반영하기 위해서다. `recompute=true`면 전부
  - D0는 종목코드가 있는 공시 전부에 채운다(OTHER 포함). 오염 판정 후보와 웹의 종목별 이력이 쓴다
  - `EventReturnTasklet`: 대상은 (종목코드, 접수번호) 키셋이고 종목마다 D-251 ~ D+20 범위의 일봉을 한 번 읽는다. 지수와 달력은 스텝 시작 때 한 번 읽는다. 끝날 때 제외 사유별 건수를 로그로 남긴다
  - 잡: `dailyStatJob`(`dailyPriceStep` → `eventDayStep` → `eventReturnStep` → `typeStatStep`), `eventReturnJob`(`eventDayStep` → `eventReturnStep`), `typeStatJob`. 세 잡 모두 date는 어제까지, run으로 같은 date 재실행
  - 나중 테스트에서 고칠 것: `BatchApplicationIntegrationTest`의 잡 목록이 9개가 된다
  - `ServerConfigurationBindingTest.인증키_환경변수가_없으면_기동이_실패한다`가 로컬에서 실패한다 - 이번 변경과 무관하다. 로컬 Windows 환경변수에 DART 키가 있어 기동이 성공한다
- 나중 테스트(2026-11-27)
  - `src/integrationTest/java/bayes/fixture/StatsRows.java`: 공시, 시세, 지수, 이벤트 수익률 행을 넣는 정적 도우미. FixtureSaver(`@TestComponent`) 대신 정적 도우미로 둔 이유: `@Import` 조합이 늘면 테스트 컨텍스트와 연결 풀이 늘어난다(PLAN-48 Deviation). event_return이 disclosure를 참조하므로 통계 테스트는 끝날 때 event_return부터 지운다(다른 테스트의 `DELETE FROM disclosure`가 외래키로 막히지 않게)
  - REQ-STAT-35는 배치 테스트 대신 `src/test/java/bayes/domain/stats/DailyReturnsRecordedTest.java`(KRX 녹화 응답의 씨에스윈드 유무상, 대한항공 유상 권리락일)와 로컬 DB 확인으로 봤다 - 이유: 녹화 응답이 권리락일 하루치뿐이라 잡을 돌릴 시세가 없다
  - `EventReturnJobIntegrationTest`의 CAR 허용 오차는 1e-4 - 이유: daily_price, market_index의 close가 소수 둘째 자리라 가상 시세가 반올림된다
- 로컬 백필 DB 실행(2026-11-27, `eventReturnJob date=2026-11-25` 3분 7초, `typeStatJob` 수 초)
  - D0 채움 431,894건. 계산 68,728건: 표본 51,997, CONTAMINATED 12,426, DUPLICATE 3,528, NO_PRICE 777, NO_ESTIMATION 0(달력이 2020-10-05부터라 2021-11-24 이후 공시는 모두 D-250에 닿는다)
  - 유형별 표본(ALL, CAR(0,0), complete): BONUS_ISSUE 245, BUYBACK 2,004, CB_ISSUE 1,127, MAJOR_STAKE 40,011, RIGHTS_ISSUE 1,156, STOCK_CANCEL 772, SUPPLY_CONTRACT 4,126. 7종 모두 visible
  - 평균 CAR(0,0) / CAR(-1,0) (윈저라이즈 없음, D1 비교용): BONUS 2.12% / 7.20%, BUYBACK 2.08% / 4.13%, CB -0.10% / 0.76%, MAJOR_STAKE -0.08% / -0.15%, RIGHTS -1.72% / -0.02%, STOCK_CANCEL 0.50% / 1.17%, SUPPLY 0.05% / 1.10%. 백필 D0가 다음 거래일이라 장중 공시의 당일 반응이 CAR(-1,0)에만 들어간다(OQ-11)
  - REQ-STAT-35: 무상증자 사건 D0 -10일 ~ +40일의 일별 수익률(기준가 기준) 중 -30% 이하는 5건이고 모두 정확히 -30.00%, 기준가 = 직전 종가인 하한가다(조정 오류가 아니다). 원주가 종가끼리 나누면 같은 범위에서 211건
  - 2026-11-27 사용자 결정(수동 확인): REQ-STAT-31은 지수와 달력을 한 번에 읽는 예외를 허용하고 DONE. REQ-STAT-01은 실시간 조회 경로가 아직 없어 WIP로 두고, 조회 경로 이슈(REQ-STAT-23)에서 확인한다(서버가 집계를 부르지 않게 아키텍처 테스트로 막는 것도 그때 검토)
  - 2026-11-27 사용자 결정: 실제 하한가는 이상치가 아니므로 REQ-STAT-35를 충족한 것으로 본다. 문구를 "권리락 조정으로 생긴 −30% 이하 수익률이 없다"로 다듬고 DONE
