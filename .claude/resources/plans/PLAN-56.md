# [PLAN-56] 게이트 1 통계 검증 판정 근거

> 이슈: #56 / 브랜치: analysis/56-gate1-judgement
> 요구사항: REQ-GATE-07, REQ-GATE-08, REQ-GATE-09, REQ-GATE-10, REQ-GATE-11, REQ-GATE-12 (참고: REQ-STAT-02, REQ-STAT-03, REQ-STAT-21, REQ-STAT-36, REQ-DATA-09, OQ-11)

## 목표
게이트 1의 Go/No-Go를 판정할 근거를 항목마다 숫자로 만든다. 판정은 사용자가 한다(REQ-GATE-12).
OQ-11에서 미룬 백필 공시의 창 선택이 지금 표본 전체와 GATE-07 부호를 좌우하므로, 그 근거를 먼저 만든다.

## 현재 상태 (2026-12-11 로컬 DB)
- 공시 432,196건이 모두 백필분이다. 실시간 수집분(`first_seen_at`)은 0건이라 유형별 장중 공시 비율을 직접 잴 수 없다
- #52 결과: CAR(0,0) / CAR(-1,0)이 BONUS 2.17 / 7.07, BUYBACK 2.02 / 4.11, CB -0.07 / 0.73, SUPPLY 0.00 / 1.09, RIGHTS -1.74 / -0.13 (%). D-1(백필 D0 기준 접수일)의 평균 AR이 크다. 장중 공시의 당일 반응일 수도 있고, 공시 전 주가 추세일 수도 있다(유상증자는 주가가 오른 뒤 발행하는 경향이 알려져 있다)

## 영향 범위
- 신규: `research/gate1/` - AR 프로필, 게이트 판정 보조 계산 (research/stats의 수익률, 시장모형 재사용)
- 신규: `research/tests/gate1/` - pytest
- 신규: `research/gate1/RESULT.md` - 집계 값만(REQ-DATA-09)
- 신규: `src/integrationTest/java/bayes/domain/stats/TypeStatLookupLatencyIntegrationTest.java` - 통계 조회 시간 측정 (#55 머지 뒤)
- 수정: `.claude/spec/requirements.md` - GATE-07 ~ 11 행에 결과 기록. 상태는 사용자 판정 뒤 사용자가 바꾼다
- 메인 코드(`src/main`)는 바꾸지 않는다. 창 선택이 D0 규칙(REQ-STAT-03) 변경이면 별도 feat 이슈로 뗀다

## 구현 계획
1. **AR 프로필** (OQ-11, REQ-GATE-07): `research/gate1/profile.py` - 유형별, 시장(ALL)별 D-5 ~ D+5 일별 평균 AR과 중앙값. 표본은 #52와 같은 대상(제외 없음, complete). 백필 D0 기준. D-1의 튐이 D-2 ~ D-5의 추세와 다른지 보고 D2의 판단 근거로 쓴다
2. **창 후보 비교** (OQ-11): 후보마다 유형별 평균 CAR과 부호. (a) CAR(0,k) 유지 (b) 백필 D0를 "접수일이 거래일이면 접수일"로 바꾼 CAR(0,k) (c) 백필은 CAR(-1,k). (b)는 Python에서만 다시 계산한다
3. **선행 연구 표** (REQ-GATE-07): 유형별 국내 실증 연구의 공시 전후 단기 반응 부호를 출처(저자, 학술지, 연도, 표본 기간, 창)와 함께 정리한다. 기준은 D1
4. **GATE-07, 09 판정 보조**: `research/gate1/gates.py` - `sample_gate(rows) -> list[type]`(ALL 시장 5일 창 표본 30건 이상인 유형, REQ-GATE-09), `sign_gate(ours, literature) -> list[type]`(부호가 같은 유형, REQ-GATE-07)
5. **GATE-08**: REQ-STAT-36 결과(#52)를 판정 근거로 옮긴다
6. **GATE-10**: 정의와 측정은 D3
7. **GATE-11**: 제외 사유별 건수와 비율(#52), CONTAMINATED 사건의 CAR을 포함 사건과 비교해 제외가 평균을 얼마나 바꾸는지 본다. NO_PRICE(상장폐지, 정지)는 CAR을 구할 수 없어 건수와 비율만
8. **정리**: `research/gate1/RESULT.md`에 GATE-07 ~ 11 판정 자료, 추적표 GATE 행에 결과 요약. 창 선택(OQ-11 후속)은 프로필과 후보 비교를 보고 사용자에게 묻는다

## 결정 필요
> 2026-12-11 사용자 결정: D1 ~ D3 모두 추천안

- [x] D1. GATE-07 비교 기준 - **A. 유형별 국내 실증 연구 1편 이상의 공시 전후 단기(±1 ~ 5일) CAR 부호를 같은 창의 우리 부호와 비교한다. 유상증자는 배정 방식 구분이 없어 "전체" 결과를 쓰고, 제3자배정과 일반공모 비교는 세부 유형이 생기는 4단계 뒤로 미룬다** / B. 기획서 예시(제3자배정 양, 일반공모 음)만 기준으로 한다. 지금 데이터로는 판정할 수 없다. 추천 A
- [x] D2. 백필 창 선택의 근거 - **A. 이 이슈에서 AR 프로필과 창 후보 비교를 만들고, 그 결과로 창 선택안과 추천을 들고 묻는다. D0 규칙 변경이면 구현은 별도 feat 이슈** / B. 로컬에서 실시간 수집을 몇 거래일 돌려 유형별 장중 공시 비율을 직접 잰 뒤 정한다. 수집 기간만큼 늦어지고, 무상증자처럼 드문 유형은 며칠로는 표본이 거의 없다 / C. 지금 정한다. 근거 없이 정하게 된다. 추천 A
- [x] D3. GATE-10 "공시 발생부터 통계 조회까지" - **A. 앱 안의 처리 시간으로 본다: 수집 시각(`first_seen_at`)부터 분류 완료까지 + 통계 조회 시간. 분류 소요는 로컬에서 app-server를 평일 장중에 한나절 돌려 DB의 `first_seen_at`, `stage_updated_at`으로 재고, 조회 시간은 Testcontainers에 실제 크기의 `type_stat`(84행)을 넣고 캐시 미적중, 적중 각각 반복해 잰다. DART 게시부터 수집까지의 폴링 지연은 REQ-NFR-01, 02(90초, 3분)가 따로 본다** / B. 통계 조회 시간만 잰다(통계를 미리 계산하는 구조인지 확인하는 기준으로 해석). 추천 A. 한나절 실행의 `first_seen_at`은 장중 공시 비율의 참고 자료(D2 B의 맛보기)도 된다

## 검증

> 먼저 테스트 확인: 완료 (2026-12-11)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| OQ-11, REQ-GATE-07 | 교차검증 | 먼저 | `research/tests/gate1/test_profile.py` | 알려진 AR 계열에서 D-5 ~ D+5 일별 평균과 중앙값 복원. 제외, 미완 사건은 빠진다. 프로필 창 안에 값이 없는 날은 그날만 빠진다. 백필 D0를 접수일로 바꾸면 프로필이 하루 당겨진다 |
| REQ-GATE-09 | 교차검증 | 먼저 | `research/tests/gate1/test_gates.py` | ALL 5일 창 표본 30건이면 통과 유형, 29건이면 아님. 통과 유형 4개면 게이트 통과, 3개면 아님 |
| REQ-GATE-07 | 교차검증 | 먼저 | `research/tests/gate1/test_gates.py` | 부호가 같은 유형 3개면 통과, 2개면 아님. 평균이 정확히 0이면 같다고 보지 않는다. 선행 연구가 없는 유형은 세지 않는다 |
| REQ-GATE-10 | 통합 | 나중 | `src/integrationTest/java/bayes/domain/stats/TypeStatLookupLatencyIntegrationTest.java` | 84행 `type_stat`에서 캐시 미적중, 적중 조회 각 N회의 p50, p99를 남긴다. p99가 1초 미만 |
| REQ-GATE-07 ~ 11, OQ-11 | 수동 | 나중 | 로컬 백필 DB, 로컬 app-server 실행 | 프로필, 창 후보, 선행 연구 표, 게이트별 숫자를 `research/gate1/RESULT.md`와 Deviation Log에 남긴다 |

- 실행: `cd research && python -m pytest` (빌드 밖, REQ-TEST-08)

## Deviation Log
- OQ-11 후속: 사용자 결정 2026-12-11, 후보 (b) 백필 D0를 접수일(거래일이면)로. REQ-STAT-03 변경과 재계산은 #57에서 한다. 이 이슈의 GATE-07 판정 근거는 `RESULT.md`의 후보 (b) 열이다
- 나중 결과: 통계 조회 p99 캐시 미적중 19.97ms, 적중 8.84ms(500회, ALL 대체 경로). 수집부터 분류까지의 측정(D3 A)은 사용자 결정으로 뒤로 미뤄 아래처럼 쟀다
- 나중 결과: 수집부터 분류까지(`first_seen_at` ~ `stage_updated_at`) 정상 상태 100건 모두 분류 완료, p50 18.5ms, p95 34.1ms, p99 49.2ms, 최대 71.4ms(nearest-rank). 통계 조회 p99를 더해도 1초보다 훨씬 작다
  - 1회차 2026-12-18 10:58 ~ 14:27 KST: 84건, p50 18.0ms, p99 = 최대 49.2ms. 인터넷 끊김으로 수집 회차 3번 중단, 다음 회차부터 정상
  - 2회차 2026-12-24 13:13 ~ 13:45 KST: 16건, p50 23.2ms, p99 = 최대 71.4ms. 중단 없음
  - 같은 jar로 로컬 app-server(수집, 분류)를 띄웠다. 100건에서 멈추고 실행을 합치는 것은 사용자 결정이다. 표본이 100건이라 p99는 위에서 두 번째 값이다
  - 실행마다 첫 수집 회차는 밀린 공시를 한꺼번에 넣는 따라잡기라 뺐다. 참고로 59건 최대 114.3ms, 74건 최대 108.4ms다
- `RESULT.md`는 `run.py`가 만드는 파일이라 GATE-08(#52 결과)과 GATE-10(실행 측정)은 싣지 않고 추적표 행과 이 로그에 둔다
- develop 병합: 백엔드가 `backend/`로 옮겨져(#62) `TypeStatLookupLatencyIntegrationTest`도 `backend/src/integrationTest`로 옮겼다
- 뼈대: `research/gate1/{profile, gates}.py`(함수가 `NotImplementedError`). 값만 있는 `ProfileSample`, `ProfileRow`, `GateResult`는 그대로 둔다
- `research/gate1/run.py`, `literature.py`: 계산 진입점과 선행 연구 표를 따로 두었다. 사건 단위 값은 export-dir의 `gate1_events.pkl`에만 쓴다 - 이유: REQ-DATA-09, `--reuse`로 재계산 없이 결과만 다시 쓴다
- `research/gate1/run.py`: GATE-07 비교 창을 k=1, 5 두 개로 하고 세 후보 모두 보인다 - 이유: 선행 연구의 창이 공시일부터 1 ~ 2일, 3일, 10일로 제각각이라 하나로 맞출 수 없다
- `research/gate1/literature.py`: CB_ISSUE, MAJOR_STAKE는 부호 없음으로 두어 GATE-07 셈에서 뺀다 - 이유: 전환사채는 연구마다 부호와 유의성이 엇갈리고(박진우, 백재승 2003 양 / 정무권, 차명준 2009 유의하지 않음), 대량보유는 원문을 확인한 국내 실증 연구를 찾지 못했다. 원문을 못 읽은 후보(재무연구 29(1) 김수인, 변진호 2016 등)는 쓰지 않았다
- `research/gate1/profile.py`: 프로필 평균은 자르지 않은 평균이다(먼저 테스트 기준). BUYBACK D+1 평균 15.27%는 한 사건(접수번호 20260205000604) 때문이고 중앙값은 0.09%다. 이 사건은 D0가 거래정지일이라 CAR 창에서는 이미 빠진다
- 발견(후속 후보, 이 이슈에서 메인 코드는 고치지 않는다): 위 사건 종목은 거래정지 뒤 재개일 종가가 정지 전 종가의 약 300배인데, 기준가(종가 - 전일대비)가 정지 전 종가와 같아 REQ-STAT-39 규칙에 걸리지 않는다(주식병합 추정). 가격제한폭(±30.5%)을 넘는 일별 수익률이 표본 사건의 D-1 ~ D+20 창에 26건 있다(MAJOR_STAKE 22). 윈저라이즈로 평균 영향은 작다
