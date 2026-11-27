# [PLAN-52] 통계 계산 Python 독립 교차검증

> 이슈: #52 / 브랜치: analysis/52-stat-crosscheck
> 요구사항: REQ-STAT-36, REQ-GATE-08, REQ-GATE-11, REQ-TEST-08 (참고: REQ-GATE-07, REQ-GATE-12, REQ-DATA-09, REQ-DATA-13, OQ-11)

## 목표
#50의 `event_return`, `type_stat`을 Java 코드를 보지 않고 REQ 문구만으로 Python에서 다시 계산해, 유형별 CAR 평균 차이가 0.1%p 이내인지 확인한다(REQ-STAT-36, GATE-08).
부호 판단(GATE-07)보다 먼저 계산이 맞는지 확인하고, 제외 사유별 건수(GATE-11)와 OQ-11의 CAR(0,k), CAR(-1,k) 비교를 함께 남긴다.

## 영향 범위
- 신규: `research/stats/` - 독립 계산 패키지(입력 읽기, D0, 일별 수익률, 시장모형, 오염과 중복, CAR, 집계, 비교)
- 신규: `research/stats/export.sh` - 로컬 DB에서 입력 테이블과 Java 결과를 CSV로 내보낸다 (D2)
- 신규: `research/tests/stats/` - pytest
- 신규: `research/stats/RESULT.md` - 집계 수준 비교 결과(D5)
- 수정: `research/pyproject.toml` - numpy, pandas, pytest 버전 고정
- 수정: `.claude/spec/requirements.md` - REQ-STAT-36, GATE-08, GATE-11 상태와 결과
- 메인 코드(`src/main`)는 바꾸지 않는다. 불일치의 원인이 Java 쪽이면 별도 fix 이슈로 뗀다 (D4)

## 구현 계획
> 독립성 원칙: Java 구현(`bayes.domain.stats`, `StatsSql`)을 읽지 않고 추적표 STAT 행과 V3~V5 스키마 주석만 보고 쓴다. 같은 사람이 같은 오해로 두 번 쓰는 것을 줄이려는 것이다. 결과가 어긋나면 그때 양쪽을 대조한다.

1. **입력**: `export.sh`가 `disclosure`(rcept_no, stock_code, rcept_dt, first_seen_at, is_correction, type_code), `disclosure_type`(type_code, is_important), `daily_price`, `market_index`와 Java 결과 `event_return`, `type_stat`, `disclosure.d0`를 CSV로 쓴다. 출력 위치는 환경변수 `BAYES_EXPORT_DIR`(커밋하지 않는 경로) (D2)
2. **거래일과 D0**: `trading_days(index_rows)`(코스피 행 날짜, REQ-DATA-07), `event_day(days, first_seen_at, rcept_dt) -> date | None`(REQ-STAT-02, 03)
3. **일별 수익률**: `daily_returns(bars) -> Series` - `종가 / (종가 - 전일대비) - 1`, 직전 거래일 행 없음 또는 기준가 != 직전 종가이고 직전 거래량 0이면 NaN, 거래량 0인 날 NaN (REQ-STAT-37, 39, 10)
4. **시장모형**: `fit_market_model(stock_ret, index_ret, days, d0) -> (model, alpha, beta)` - D-250 ~ D-30 유효 관측치 120 이상이면 OLS, 미만이면 시장조정. 달력이 D-250에 닿지 않으면 NO_ESTIMATION (REQ-STAT-07, 08, 13, 14)
5. **표본 선별**: `screen(events) -> excluded_reason` - 정정 아닌 공시만 대상. 같은 종목 중요 공시가 D-5 ~ D+20(상대의 D0 기준)에 있으면 CONTAMINATED, 같은 종목, 유형, D0에 접수번호가 앞선 공시가 있으면 DUPLICATE. 정정, 비중요는 오염원이 아니고 중복끼리는 오염이 아니다 (REQ-STAT-11, 14)
6. **CAR**: `event_cars(...) -> dict` - D0 시장의 지수로 AR, CAR(0,k)와 CAR(-1,k) (k = 0, 1, 5, 20). 창 안 NaN이면 그 창만 None. D0 행 없으면 NO_PRICE. D+20 달력 유무로 complete (REQ-STAT-06, 09, 10, 40, OQ-11)
7. **집계**: `aggregate(samples) -> DataFrame` - 제외 없음, complete, 창 값 있는 사건만. (type, market, win)과 ALL. 1% 윈저라이즈 평균, 원값 중앙값, CAR > 0 비율, t값, period, visible(30) (REQ-STAT-12, 15 ~ 21). 분위 정의는 D3
8. **비교와 리포트**: `compare(py, java) -> report` - type_stat 키별 mean_car 차이, 사건 단위 d0, excluded_reason, model, CAR 불일치 건수, 제외 사유별 건수(GATE-11), 유형별 CAR(0,k) vs CAR(-1,k) 평균(OQ-11). 집계 결과만 `RESULT.md`에 남긴다 (REQ-STAT-36, D5)
9. **추적표**: 결과에 따라 REQ-STAT-36 DONE, GATE-08, GATE-11 결과 기록(게이트 판정은 사용자)

## 결정 필요
> 2026-11-27 사용자 결정: D1 ~ D5 모두 추천안

- [x] D1. 대조 입력 - **A. 같은 로컬 DB의 원천 테이블(시세, 지수, 공시, 유형)에서 다시 계산** / B. 가격을 KIS 수정주가로 바꿔 계산(REQ-DATA-13). REQ-STAT-36의 0.1%p는 "같은 표본"의 계산 차이를 보는 기준이다. B는 수익률 정의(기준가 조정 대 수정주가)와 출처 차이가 섞여 계산 오류를 가려내지 못하고, KIS 호출 수천 건이 든다. 출처 비교가 필요하면 별도 이슈로 뗀다. 추천 A
- [x] D2. DB에서 읽는 방식 - **A. `docker exec`로 컨테이너 안 psql `\copy`를 써서 CSV로 내보내고 Python은 CSV만 읽는다** (컨테이너의 `POSTGRES_USER`, `POSTGRES_DB`를 컨테이너 안에서 쓰므로 접속 정보를 스크립트나 에이전트가 읽지 않는다. 절대 규칙 F) / B. psycopg 의존성을 넣고 연결 정보 환경변수로 직접 조회. 추천 A. 내보낸 CSV는 종목별 시세라 커밋하지 않는다
- [x] D3. 윈저라이즈 분위 정의 - **A. 1%, 99% 분위를 선형 보간(numpy 기본 `linear`)으로 구하고 그 값으로 자른다** / B. 개수 기준으로 양 끝 1% 개수만큼 자른다(scipy `mstats.winsorize`). REQ-STAT-16은 "상, 하위 1% 윈저라이즈"만 말한다. 정의 차이는 계산 오류가 아닌데 표본이 작은 키(BONUS 245건)에서 0.1%p 판정을 흔들 수 있다. A로 대조하고 B와의 차이는 리포트에 참고로만 남긴다. 추천 A
- [x] D4. 판정 범위와 불일치 처리 - 판정 대상: **A. type_stat의 visible 키 전체(7유형 x 3시장 x 4창)의 mean_car 차이가 모두 0.1%p 이내** / B. ALL 시장만. 사건 단위 불일치(d0, 제외 사유, CAR 1e-6 초과)는 판정 기준이 아니라 원인 추적용으로 건수를 보고한다. 원인이 Java 쪽 버그면 이 이슈에서 고치지 않고 fix 이슈를 연다(먼저 테스트를 다시 확인받아야 하므로). 추천 A
- [x] D5. 결과를 어디에 남기나 - **A. 집계 값(유형, 시장, 창별 평균, 표본 수, 제외 사유 건수, 차이)만 `research/stats/RESULT.md`에 커밋, 사건 단위 결과는 `BAYES_EXPORT_DIR`에만** / B. 계획서 Deviation Log에만. 종목별, 날짜별 수익률은 공개하지 않는다는 REQ-DATA-09에 맞춰 사건 단위는 레포(비공개라도)에 두지 않는다. A면 다시 돌릴 때마다 같은 파일이 갱신돼 차이를 diff로 본다. 추천 A

## 검증

> 먼저 테스트 확인: 완료 (2026-11-27)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-02, 03 | 교차검증 | 먼저 | `research/tests/stats/test_event_day.py` | 거래일 15:29 수집은 그날, 15:30은 다음 거래일. 비거래일 수집은 다음 거래일. 백필은 rcept_dt 다음 거래일(거래일, 휴일 모두). 달력이 없으면 None |
| REQ-STAT-37, 39, 10 | 교차검증 | 먼저 | `research/tests/stats/test_returns.py` | `종가 / (종가 - 전일대비) - 1`. 상장 첫날 NaN. 기준가 != 직전 종가 + 직전 거래량 0이면 NaN, 직전 거래량 있으면 값. 거래량 0인 날 NaN |
| REQ-STAT-07, 08, 13, 14 | 교차검증 | 먼저 | `research/tests/stats/test_market_model.py` | 알려진 직선에서 alpha, beta 복원. 관측치 120 MARKET_MODEL, 119 MARKET_ADJ. D-250, D-30 포함, D-251, D-29 제외. D0 뒤 값을 바꿔도 같다. 달력이 D-249부터면 NO_ESTIMATION, D-250부터면 아님 |
| REQ-STAT-11, 14 | 교차검증 | 먼저 | `research/tests/stats/test_screening.py` | 다른 중요 공시 D-5, D+20 오염, D-6, D+21 아님. 같은 날 오염. 정정, 비중요는 오염원 아님. 같은 유형, 같은 D0 중복끼리는 오염 아님, 접수번호가 늦은 쪽 DUPLICATE |
| REQ-STAT-06, 09, 10, 40 | 교차검증 | 먼저 | `research/tests/stats/test_cars.py` | CAR(0,k)가 AR 합, CAR(-1,k)는 D-1 포함. D+3 정지면 (0,5), (0,20)만 None. D0 행 없으면 NO_PRICE. 추정 구간 중 코스닥에서 유가로 옮긴 종목은 전 구간 코스피 지수. D+20 달력 없으면 complete False |
| REQ-STAT-12, 15 ~ 21 | 교차검증 | 먼저 | `research/tests/stats/test_aggregate.py` | 100건에서 1%, 99% 분위로 자른 평균(D3). 중앙값은 원값. CAR 0은 승에 들지 않는다. t값. 표본 29 visible False, 30 True. ALL = KOSPI + KOSDAQ. 제외, 미완 행은 빠진다 |
| REQ-STAT-36 | 교차검증 | 나중 | `research/tests/stats/test_compare.py` | 작은 가상 Java 결과와 Python 결과에서 차이 0.1%p 경계(0.0999%p 통과, 0.1001%p 실패), 키 누락 보고 |
| REQ-STAT-36, GATE-08, GATE-11, OQ-11 | 수동 | 나중 | 로컬 백필 DB | export 후 전체 실행. visible 키별 mean_car 차이, 사건 단위 불일치 건수, 제외 사유별 건수, CAR(0,k)와 CAR(-1,k) 평균을 `RESULT.md`와 Deviation Log에 남긴다 |

- 실행: `cd research && python -m pytest` (빌드 밖, REQ-TEST-08)

## Deviation Log
- 뼈대: `research/stats/{calendar, returns, model, screening, cars, aggregate}.py`(함수가 `NotImplementedError`). 값만 있는 `research/stats/types.py`(Bar, Event, Fit, EventResult, Sample, StatRow, 상수)는 그대로 둔다
- 테스트 표시는 Java `@Tag` 대신 `pytest.mark.req("REQ-…")`(pyproject에 marker 등록)
- 실행을 `python -I`에서 `cd research && python -m pytest`로 바꿨다 - 이유: `-I`는 사용자 site-packages를 빼서 pytest를 찾지 못한다. 대신 `pythonpath = ["."]`로 `research`만 경로에 넣는다
- 먼저 테스트가 정하지 않은 것: 한 사건이 여러 제외 사유에 걸릴 때(예: DUPLICATE이면서 CONTAMINATED) 어느 사유를 남길지는 REQ에 없다. 집계에는 영향이 없어(둘 다 빠진다) 테스트로 고정하지 않고, 전체 실행의 사건 단위 비교에서 차이가 나면 보고한다
- `research/stats/cars.py`: `compute_event`에 키워드 인자 `stock_ret`, `index_ret`(미리 계산한 수익률)를 더했다 - 이유: 전체 실행에서 같은 종목 수익률을 사건마다 다시 계산하지 않으려고. 먼저 테스트의 호출 형태는 그대로다
- `research/stats/model.py`: 추정 구간 지수 수익률의 분산이 0이면 시장조정모형으로 둔다 - 이유: OLS를 풀 수 없다. 실제 데이터에서는 생기지 않는다고 본다
- `research/stats/run.py`: 제외 사유가 겹치면 시세 사유(NO_PRICE, NO_ESTIMATION)를 먼저, 그다음 CONTAMINATED, DUPLICATE 순서로 하나만 남긴다 - 이유: REQ에 순서가 없다. 집계에는 영향이 없고 사건 단위 비교에서 Java와 다르면 보고한다
- `research/stats/run.py`: 비교와 리포트를 실행하는 진입점을 `compare.py`와 나눴다. 판정 로직(`compare_type_stat`)만 `compare.py`에 두어 나중 테스트 대상으로 삼는다
- `research/stats/run.py`: D0 불일치를 pandas `!=`로 세다가 None끼리를 다르다고 세어 302건으로 잘못 나왔다. 값끼리 비교로 고쳤다(0건) - 이유: 리포트 버그
- 로컬 백필 DB 전체 실행(2026-11-27, 내보내기 약 30초, 계산 약 45초, 기준일 2026-11-25)
  - 내보내기: disclosure 432,196, daily_price 3,938,338, market_index 3,012, event_return 68,728, type_stat 84행
  - REQ-STAT-36: visible 키 84개 모두 통과, 최대 차이 0.000000%p
  - 사건 단위: D0 0 / 432,196건 다름. 대상 68,728건 양쪽 같음. 시장, 모형, CAR, complete 불일치 0. 제외 사유 898건(모두 Python CONTAMINATED, Java DUPLICATE. 겹칠 때 남기는 순서 차이)
  - GATE-11 제외 사유별 건수(Python 기준, 대상 68,728): CONTAMINATED 13,324, DUPLICATE 2,630, NO_PRICE 777, NO_ESTIMATION 0. 유형별 표는 `RESULT.md`
  - D3 참고: 개수 기준 윈저라이즈로 바꾸면 visible 키 최대 0.155%p 달라진다. 분위 정의를 맞추지 않았으면 계산이 같아도 0.1%p를 넘었을 것이다
  - OQ-11: 윈저라이즈 평균 CAR(0,0) / CAR(-1,0) - RIGHTS -1.74 / -0.13, CB -0.07 / 0.73, BUYBACK 2.02 / 4.11, STOCK_CANCEL 0.41 / 1.14, BONUS 2.17 / 7.07, SUPPLY 0.00 / 1.09, MAJOR_STAKE -0.11 / -0.18 (%)
- 리뷰 반영(logic, security): `compare_type_stat`에 기대 키(7유형 x 3시장 x 4창)를 넘겨 빠진 키와 빈 판정을 실패로 본다. 판정 실패 시 종료 코드 1. `--base-date`가 달력 끝보다 앞이면 complete와 오염 판정용 달력을 기준일까지로 자른다(D0는 Java와 같이 전체 달력). `.gitignore`에 `research/**/*.csv`. 다시 실행해 같은 결과(84키 통과)
