# [PLAN-98] 실제 주가 변화와 구간별 건수 통계

> 이슈: #98 / 브랜치: feat/98-price-change-stats
> 요구사항: REQ-STAT-41, REQ-STAT-42, REQ-STAT-10, REQ-STAT-16, REQ-STAT-21, REQ-STAT-22, REQ-STAT-29, REQ-STAT-36, REQ-DB-03, REQ-DB-13, REQ-DB-14

## 목표
상세 화면(#97)이 보일 실제 주가 변화와 구간별 건수를 네 기간에 대해 계산하고 집계한다. 지금 있는 CAR 값은 바꾸지 않는다.

## 지금 상태에서 확인한 것
- 로컬 DB로 미리 계산하면(5일, 49,146건) 유형별 평균은 CAR와 0.8%p 안에서 비슷하지만, 사건 하나하나는 17%가 부호가 다르다. 변동이 0인 사건은 566건(약 1%)이다
- `type_stat`을 읽는 화면과 메시지는 아직 없다. 재계산하는 동안 통계가 비어도 사용자에게 영향이 없다
- `eventReturnJob`은 complete가 아닌 행만 다시 계산한다. 이미 끝난 행에는 새 값이 채워지지 않는다

## 영향 범위
- 신규: `backend/src/main/java/bayes/domain/stats/PriceChanges.java` - 창별 실제 주가 변화
- 신규: `backend/src/main/resources/db/migration/V5_3__price_change.sql` - 새 컬럼과 재계산 표시
- 수정: `backend/src/main/java/bayes/domain/stats/` - `EventReturn`, `EventReturnCalculator`, `TypeStat`, `TypeStatRule`(구간 경계)
- 수정: `backend/src/main/java/bayes/persistence/` - `StatsSql`, `JdbcEventReturnRepository`, `JdbcTypeStatRepository`, `CachedTypeStatQuery`
- 수정: `research/stats/` - 독립 계산과 비교, `RESULT.md`
- 수정: `requirements.md`

## 구현 계획
> 의존 방향 순서.

1. **domain/stats**: `EventReturnCalculator.calculate(EventInput)`가 `EventReturn.change()`(`PriceChanges`: win0, win1, win5, win20)를 채운다. 일별 수익률을 곱하고, CAR가 null인 창은 null이다 (REQ-STAT-41)
2. **migration**: `event_return`에 ret_0_0, ret_0_1, ret_0_5, ret_0_20, `type_stat`에 mean_ret, median_ret, ret_win_rate, car_bins, ret_bins(정수 8개 배열). 이미 있는 `event_return` 행은 complete를 false로 되돌려 다음 배치가 스스로 다시 계산하게 하고, `type_stat`은 비운다. 둘 다 배치가 다시 만드는 값이다 (REQ-DB-13, REQ-DB-14)
3. **persistence**: upsert에 새 컬럼. 집계는 한 쿼리를 유지하고 구간은 `width_bucket(값, 경계 배열)`로 센다. 경계는 `TypeStatRule`에만 둔다. 캐시에 남은 옛 형식을 읽지 않게 키 앞부분을 바꾼다 (REQ-STAT-42, REQ-STAT-22, REQ-STAT-23)
4. **재계산**: 로컬 백필 DB에서 `eventReturnJob`, `typeStatJob`을 돌린다. CAR 쪽 집계가 재계산 전과 같은지 비교한다 (REQ-STAT-29)
5. **research**: 주가 변화와 구간별 건수를 따로 구현해 비교하고 결과를 적는다 (REQ-STAT-36)

범위 밖: API, 화면, 표시 문자열(#97)

## 결정 필요
없음. 지표와 구간은 시안 확정 때, 작업 나누기는 PLAN-97 D1에서 정했다 (2027-01-01)

## 검증

> 먼저 테스트 확인: 완료 (2027-01-01)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-41 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/stats/EventReturnCalculatorTest.java` | 더하지 않고 곱한다, 창마다 D0부터 D+k까지, D−1은 뺀다, 시장을 빼지 않는다, 정지일이나 지수가 없는 날이 있으면 CAR와 함께 null |
| REQ-DB-13, REQ-STAT-29 | 저장소 | 나중 | `backend/src/integrationTest/java/bayes/persistence/JdbcEventReturnRepositoryIntegrationTest.java` | 네 값 저장, null 저장, 덮어쓰기 |
| REQ-STAT-42, REQ-STAT-21 | 배치 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/stats/TypeStatJobIntegrationTest.java` | 경계(−15%, −10%, −5%, 0, 5%, 10%, 15%)의 값과 바로 아래, 구간 합 = sample_n, 평균만 윈저라이즈, 변동 0은 비율에서 빠지고 0~5% 구간에 들어감, 29건과 30건, 다시 돌려도 같은 값 |
| REQ-STAT-23 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/persistence/CachedTypeStatQueryIntegrationTest.java` | 새 값이 캐시를 거쳐도 같다 |
| REQ-STAT-36 | 교차검증 | 나중 | `research/tests/stats/test_price_change.py`, `python -m stats.run` | 평균 차이 0.1%p 이내, 구간별 건수 일치, CAR 값은 그대로 |

## Deviation Log
- 뼈대: `backend/src/main/java/bayes/domain/stats/PriceChanges.java`
- 뼈대: `backend/src/main/java/bayes/domain/stats/EventReturn.java`(`change` 추가), `EventReturnCalculator.java`(빈 값을 넣어 둔다. 예외를 던지면 이미 있는 CAR 테스트까지 깨진다)
- `EventReturnCalculator.java`, `research/stats/cars.py`: 주가 변화를 소수 12자리로 맞춘다 - 이유: 곱셈 오차로 정확히 0%나 −5%인 값이 경계를 넘는다. 맞추지 않으면 5일 창 49,146건 중 257건이 옆 구간으로 가고, 변동 0인 138건이 "0보다 큼"으로 세어진다(로컬 DB, 2027-01-01). 오차 테스트 2개를 나중 테스트로 더했다
- `JdbcTypeStatRepositoryIntegrationTest.java`: 구간 경계, 변동 0, 윈저라이즈 시나리오를 `TypeStatJobIntegrationTest` 대신 여기에 썼다 - 이유: 집계 SQL을 잡 없이 바로 검증하고, 값 준비 도우미가 이미 있다. 29건과 30건은 이미 있는 테스트가 본다
- `CachedTypeStatQuery.java`: 키 앞부분을 `stat:v2:`로 바꿨다 - 이유: 옛 키는 무효화 대상에서 빠지지만 읽지 않고 24시간 뒤 사라진다
- 통합 테스트의 재실행 비교: 행을 JSON 글자로 바꿔 비교한다 - 이유: 배열 컬럼은 드라이버 객체끼리 값이 같아도 같지 않다
- `StatsSql.java`(`SELECT_TARGETS_AFTER`): 완료된 행이라도 CAR만 있고 주가 변화가 비어 있으면 다시 계산한다 - 이유: V5_3 적용 뒤 옛 배치가 돌면 주가 변화가 빈 완료 행이 남는다(logic-reviewer 지적, 사용자 승인 2027-01-01)

## 배포 안내
- V5_3을 적용하면 `type_stat`이 비고, `eventReturnJob` 다음 `typeStatJob`이 돌아야 다시 채워진다. `typeStatJob`만 먼저 돌리면 0행으로 끝난다
- V5_3 적용 전에 실패한 통계 잡은 이어 돌리지 않고, 새 run 값으로 `eventReturnJob`, `typeStatJob`을 처음부터 돌린다. 이어 돌리면 통계가 비거나 일부 종목만으로 집계된다
