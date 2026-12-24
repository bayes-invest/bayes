# [PLAN-57] 백필 공시 D0를 접수일 기준으로 변경

> 이슈: #57 / 브랜치: feat/57-backfill-d0-filing-day
> 요구사항: REQ-STAT-03, REQ-STAT-36, REQ-GATE-07, REQ-GATE-08, REQ-GATE-09, REQ-GATE-11 (참고: REQ-STAT-02, REQ-STAT-04, REQ-STAT-29, REQ-DATA-09, OQ-11)

## 목표
백필 공시의 D0를 "접수일이 거래일이면 접수일, 아니면 다음 거래일"로 바꿔 장중 공시의 첫날 반응을 CAR 창에 넣는다(OQ-11 후속 결정, PLAN-56).
로컬 DB를 새 규칙으로 다시 계산하고 게이트 1 판정에 쓸 숫자를 갱신한다. 판정은 사용자가 한다(REQ-GATE-12).

## 영향 범위
- 수정: `src/main/java/bayes/domain/stats/EventDay.java` - 백필 분기만. 실시간 분기(REQ-STAT-02)는 그대로
- 수정: `research/stats/calendar.py` - 같은 규칙을 독립으로 구현
- 수정: `research/gate1/profile.py`, `run.py` - 후보 (a), (c)가 `stats.calendar.event_day`를 "지금 규칙"으로 쓰고 있어, 그대로 두면 (a)가 (b)와 같아진다. 옛 규칙을 gate1 안에 고정한다
- 수정: 테스트 `EventDayTest`, `EventReturnJobIntegrationTest`, `research/tests/stats/test_event_day.py`, `research/tests/gate1/test_profile.py`
- 갱신: `research/stats/RESULT.md`, `research/gate1/RESULT.md` - 스크립트가 다시 만든다. 집계 값만(REQ-DATA-09)
- 수정: `.claude/spec/requirements.md` STAT-03, STAT-36, GATE-07 ~ 09, 11 행, `.claude/spec/open-questions.md` OQ-11
- 바꾸지 않는 것: 스키마와 마이그레이션, 창(REQ-STAT-09), 추정 구간, 오염 판정 규칙. D0가 옮겨지면 이 구간들은 저절로 따라 움직인다

## 구현 계획
1. **domain**: `EventDay.resolve(Instant firstSeenAt, LocalDate rceptDt, TradingDays days): Optional<LocalDate>` - 시그니처 그대로. 수집 시각이 없을 때 접수일이 거래일이면 접수일, 아니면 다음 거래일. 달력이 그 날까지 없으면 empty (REQ-STAT-03)
2. **research 규칙**: `stats.calendar.event_day(days, first_seen_at, rcept_dt)`의 백필 분기를 같은 규칙으로. Java 코드를 옮기지 않고 REQ에서 따로 쓴다 (REQ-STAT-36)
3. **research/gate1**: 옛 규칙 `next_day_d0(days, rcept_dt) -> date | None`을 두고 후보 (a), (c)가 쓴다. 후보 (b)를 채택 규칙으로 표시하고 GATE-11 제외 사유와 GATE-12 참고 절을 (b) 기준으로 바꾼다 (REQ-GATE-07, 11)
4. **로컬 재계산**: 새 jar로 `eventReturnJob date=2026-11-25 recompute=true` → `typeStatJob date=2026-11-25`. 기준일은 #56과 같게 두어 달라진 값이 D0 규칙 때문임을 알 수 있게 한다 (REQ-STAT-29)
   - `recompute=true`가 꼭 필요하다. 없으면 D0가 이미 있는 옛 공시는 다시 계산하지 않아 두 규칙이 한 통계에 섞인다
5. **교차검증과 게이트 숫자**: `export.sh` → `python -m stats.run` → `python -m gate1.run`(`--reuse` 없이). 추적표 GATE 행의 숫자를 갱신한다 (REQ-STAT-36, REQ-GATE-07 ~ 09, 11)
6. **한계 기록**: REQ-STAT-03 행에 적는다. 백필은 접수 시각이 없어 15:30 뒤에 나온 공시도 접수일이 D0다. 이 공시의 반응은 D+1에 나오므로 CAR(0,0)은 작게 잡히고, 실시간 수집분(REQ-STAT-02)과 D0 기준이 다르다

## 결정 필요
> 2026-12-24 사용자 결정: D1 추천안(A)

- [x] D1. CAR(-1, +k) 저장 유지 여부 (OQ-11) - **A. 유지한다. 스키마와 계산을 그대로 두고 뜻만 "접수일 전날 포함"으로 바뀐다. 유상증자, CB처럼 공시 전 추세가 섞인 유형을 살펴볼 때 쓴다. `type_stat`과 화면에는 지금처럼 쓰지 않는다** / B. 없앤다. 백필 D0 비교라는 원래 목적은 끝났다. 열 4개 삭제는 마이그레이션을 두 번에 나눠야 하고, 나중에 다시 필요하면 전체를 재계산한다. 추천 A

## 검증

> 먼저 테스트 확인: 완료 (2026-12-24)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-03 | 단위 | 먼저 | `src/test/java/bayes/domain/stats/EventDayTest.java` | 백필: 접수일이 거래일이면 그날(다음 날이 휴장이어도 그날), 토요일과 평일 휴장일이면 다음 거래일, 달력의 마지막 거래일이면 그날, 달력보다 뒤면 empty. 실시간 케이스는 그대로 통과 |
| REQ-STAT-03, 36 | 교차검증 | 먼저 | `research/tests/stats/test_event_day.py` | 위와 같은 경계를 Python에서 독립으로 |
| REQ-GATE-07 | 교차검증 | 먼저 | `research/tests/gate1/test_profile.py` | 옛 규칙 `next_day_d0`: 거래일이면 다음 거래일, 휴일이면 다음 거래일, 달력 마지막 날이면 None. 기존 케이스는 그대로 |
| REQ-STAT-03, 04, 29 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/EventReturnJobIntegrationTest.java` | 접수일이 거래일인 백필 공시의 D0가 접수일. 옛 규칙의 D0와 결과가 남아 있어도 `recompute=true`면 D0와 CAR가 새 규칙으로 바뀐다. 기존 케이스는 준비 데이터의 접수일을 D0에 맞춘다 |
| REQ-STAT-36, REQ-GATE-07 ~ 09, 11 | 수동 | 나중 | 로컬 백필 DB | visible 키의 평균 차이 0.1%p 이내, 사건 단위 D0 불일치 0건. #56의 후보 (b) 값과 새 `type_stat`이 같은지 대조하고, 다르면 원인을 적는다 |

- 기존 먼저 테스트(PLAN-50, 52)의 백필 케이스는 기대값이 바뀐다 - 이유: REQ-STAT-03 자체가 바뀐다. 실시간 케이스는 고치지 않는다
- 실행: `cd backend && ./gradlew build`, `cd research && python -m pytest`

## Deviation Log
- 뼈대: `research/gate1/profile.py`의 `next_day_d0`(`NotImplementedError`). `EventDay.resolve`와 `event_day`는 이미 있어 뼈대 없이 옛 구현으로 빨간불을 확인한다
- 재계산(2026-12-24, `bayes-57.jar`, 기준일 2026-11-25, `recompute=true run=plan57-1`): D0가 430,849건 바뀌었다. 대상 68,784건 - 표본 52,054, CONTAMINATED 12,446, DUPLICATE 3,527, NO_PRICE 757. 대상이 56건 는 것은 기준일에 접수한 공시의 D0가 이제 기준일로 정해지기 때문이다(전에는 다음 거래일이 달력에 없어 비어 있었다)
- 교차검증: visible 키 84개 최대 차이 0.000000%p, D0 불일치 0 / 432,429건, 제외 사유 894건 불일치(겹칠 때 남기는 사유 순서 차이, PLAN-52와 같은 원인)
- 게이트 1 숫자: `--reuse` 없이 다시 계산한 후보 (a), (b), (c)의 평균 CAR 표가 #56과 같다. 주가 출처 전환(#70)도 이 값을 바꾸지 않았다. 새 `type_stat`은 후보 (b)와 같다
- 발견(판정 때 볼 점, 규칙은 바꾸지 않는다): 유상증자는 당일 CAR(0,0)이 +1.80%(t 8.0), 출처 논문과 같은 창인 CAR(-1,+1)이 +1.24%(t 2.9, 논문 -13.83%)로 선행 연구와 반대이고 5일은 -0.61%(t -1.4)다. 논문은 주주배정만 다루고 우리 유형에는 제3자배정이 섞여 있다. 오염 사건을 넣으면 5일이 +2.37%다. GATE-07 셈에서 유상증자를 빼도 1일, 5일 모두 4개라 기준 3개를 넘는다
- 가격제한폭(±30.5%)을 넘는 일별 수익률이 표본 사건 창에 34건 있다(MAJOR_STAKE 30). #56의 26건에서 는 8건 중 7건은 종목의 마지막 시세일에 접수한 대량보유 공시다. 전에는 D0(다음 거래일)에 시세가 없어 NO_PRICE였는데 이제 표본에 들어온다(창 0에만, CAR(0,0) -32% ~ -76%). 나머지 1건은 창이 하루 앞으로 옮겨져서다. MAJOR_STAKE의 NO_PRICE가 473건에서 453건으로 준 것도 주로 같은 이유다
