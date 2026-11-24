# [PLAN-41] 종목 마스터와 가격 출처 조사

> 이슈: #41 / 브랜치: analysis/41-stock-master-price-source
> 요구사항: REQ-PRE-06, REQ-PRE-03, REQ-DATA-06, REQ-DATA-11, REQ-STAT-37 / 후속: REQ-COL-27, REQ-STAT-26 / 열린 질문: OQ-22, OQ-23, OQ-24
> 결정: ADR-0008 (비상업 운영과 KRX Open API 가격 출처, 2026-11-24)

## 목표
종목 마스터(1단계)와 가격 적재(2단계)를 만들기 전에 데이터 출처를 확정한다.
1단계 조사에서 무료 시세 출처가 모두 공개 이용을 제한한다는 것을 확인했고, 비상업 운영과 KRX Open API를 서비스 출처로 정했다(ADR-0008). 2단계에서는 KRX Open API의 실제 응답으로 필드와 수익률 계산 방식을 확정하고 OQ-22를 닫는다. KIS는 교차검증용으로만 본다. 크롤링은 쓰지 않는다(절대 규칙 E).

## 선행 조건
- (2단계 전, 필수) KRX Open API 인증키와 API별 이용 승인. 사용자가 신청한다: 유가증권 일별매매정보, 코스닥 일별매매정보, 유가증권 종목기본정보, 코스닥 종목기본정보, KOSPI 시리즈 일별시세정보, KOSDAQ 시리즈 일별시세정보
- (2단계, 선택) KIS Open API 실전 앱키. 있으면 등락률 기반 수익률을 KIS 수정주가와 교차검증한다

## 진행 단계

| 단계 | 내용 | 키 | 산출 |
|---|---|---|---|
| 1 | 공식 문서와 약관 조사, 출처 결정 | 불필요 | ADR-0008, 추적표 변경, OQ-23, OQ-24, PRE-03, PRE-06 중간 결과 |
| 2 | KRX Open API 실제 호출: 필드, 상장폐지 종목, 기준가 조정, 지수. (선택) KIS 교차검증 | KRX 필요 | 추적표 PRE-06, DATA-06 DONE, STAT-37 계산식 확정, 녹화 응답, OQ-22 해결 |

단계마다 PR을 연다(D3). 2단계 PR이 머지되면 이슈를 닫는다.

## 영향 범위
- 신규: `docs/adr/0008-non-commercial-krx-data.md` (1단계)
- 수정: `.claude/spec/requirements.md` - ADR-0008의 폐기, 신설, 수정, 재검토. PRE-03, PRE-06 중간 결과 (1단계). 2단계 결과 (2단계)
- 수정: `.claude/spec/open-questions.md` - OQ-21, OQ-22 갱신, OQ-23, OQ-24 신설 (1단계). OQ-22 해결 (2단계)
- 수정: `.claude/spec/README.md` 진행 결정, `docs/adr/README.md` 목록 (1단계)
- 수정: `.env.example`, `.claude/spec/secret-convention.md` - `KRX_API_KEY`, `KIS_APP_KEY`, `KIS_APP_SECRET` (1단계)
- 신규: `src/test/resources/krx/` - 인증 값을 지운 녹화 응답과 README (2단계). 계약 테스트는 KRX client 이슈에서 쓴다
- 신규: `research/` 아래 확인 스크립트 (2단계). 키는 환경변수로만 읽는다
- 메인 코드(`src/main`)는 바꾸지 않는다
- 후속(KRX client 이슈): `SecretMasking`에 KRX 인증키 추가(REQ-BASE-53), `client/kis` 제거 또는 research로 이동, `ExternalSource`에 KRX, `rules/client.md` 마스킹 목록과 `rules/module.md`의 KIS 언급 갱신, KRX RateLimiter와 하루 호출 상한(REQ-STAT-38)

## 조사 계획

1. **문서와 약관 (1단계, 완료)** (REQ-PRE-03, REQ-PRE-06)
   - KIS, KRX Open API, 공공데이터포털, 코스콤 정보이용정책의 이용 조건 비교 → ADR-0008
   - KIS API 사양(공식 GitHub 예제) → PRE-03 중간 결과
2. **KRX 일별매매정보 (2단계)** (REQ-PRE-06, REQ-DATA-11, REQ-STAT-37)
   - 응답 필드: 시장 구분, 상장주식수, 종가, 전일대비, 등락률의 이름과 형식
   - 기준가 조정: 액면분할, 무상증자, 감자, 유상증자 권리락이 있었던 종목 몇 개에서 그날 전일대비가 조정 기준가로 계산되는지
   - 신규 상장 첫날, 장기 거래정지 뒤 재개일의 전일대비
   - 하루치 전 종목 호출 수와 응답 크기, 과거 날짜(2021년) 조회
   - 당일분 제공 시각: 평일 18:00에 당일 데이터가 있는지 (REQ-STAT-26)
   - 인증키 전달 위치(헤더 `AUTH_KEY`인지) (REQ-BASE-53)
   - `daily_price`에 둘 컬럼(종가, 전일대비, 등락률, 거래량) (REQ-DB-10)
3. **상장폐지와 공시 당시 시장 (2단계)** (REQ-DATA-06, OQ-22)
   - 2021~2025년 상장폐지 종목이 폐지 전 날짜 응답에 있는지
   - 코넥스에서 코스닥으로 옮긴 종목의 이전 전 날짜 시장 구분
4. **지수 (2단계)** (REQ-DATA-07)
   - KOSPI, KOSDAQ 지수 일별시세의 필드와 조회 범위
5. **교차검증 (2단계, 선택)** (REQ-DATA-13)
   - KIS 키가 있으면 분할, 증자 종목 표본으로 등락률 기반 수익률과 KIS 수정주가 수익률을 비교
6. **기록** - 추적표, OQ-22 해결, 녹화 응답

## 결정 필요
- [x] D1. 시장 구분, 상장주식수 비교 후보 - **KIS 종목 기본 정보 + KRX Open API + 공공데이터포털 주식시세정보** (사용자 선택, 추천은 KIS + KRX였다)
- [x] D2. OQ-22 결정 시점 - **이 이슈 2단계 끝에 조사 결과로 결정**하고 `open-questions.md`(되돌리기 무거우면 ADR)에 기록 (OQ-22)
- [x] D3. 진행 방식 - **단계별 PR**. 1단계 PR을 먼저 머지하고 키를 받은 뒤 2단계 PR. 이슈는 2단계 머지 뒤 닫는다
- [x] D4. 키 이름 - `KIS_APP_KEY`, `KIS_APP_SECRET`, `KRX_API_KEY` (기존 `{출처}_{종류}` 형식). 공공데이터포털은 예비 출처가 되어 키 이름을 두지 않는다
- [x] D5. 운영 방식과 가격 출처 - **비상업 운영, KRX Open API, 등락률 기반 수익률, 집계 통계만 공개** (2026-11-24 사용자 결정, ADR-0008)

## 검증

> 먼저 테스트 확인: 해당 없음 (조사 이슈. 순수 로직이 없다)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-PRE-06 | 수동 | - | 추적표 PRE-06 행 | KRX 응답의 시장 구분, 상장주식수 필드와 기준 일자가 녹화 응답 근거와 날짜로 적혀 있다 |
| REQ-DATA-06 | 수동 | - | 추적표 DATA-06 행, OQ-22 | 상장폐지 종목이 폐지 전 날짜 응답에 있는지 결론과 근거 |
| REQ-STAT-37 | 수동 | - | 추적표 STAT-37 행 | 기업 행위가 있던 종목에서 전일대비가 조정 기준가로 계산됨을 녹화 응답으로 확인 |
| REQ-STAT-26 | 수동 | - | 추적표 STAT-26 행 | 당일분 제공 시각을 확인해 적재 시각을 확정 |
| REQ-DB-10 | 수동 | - | 추적표 DB-10 행 | `daily_price` 컬럼 확정 |
| REQ-PRE-03 | 수동 | - | 추적표 PRE-03 행 | (선택) KIS 실호출 결과 |
| REQ-DATA-11 | 계약 자료 | 나중 | `src/test/resources/krx/README.md` | 녹화 응답에 인증 값이 없다 |

## Deviation Log
- 2026-11-24: 1단계에서 출처별 이용 조건을 보다가, 무료 출처가 모두 공개 이용을 제한한다는 것을 확인했다. 사용자가 비상업 운영을 정해 가격 출처를 KIS에서 KRX Open API로 바꿨다(ADR-0008). 2단계의 주 대상이 KIS 실호출에서 KRX 실호출로 바뀌었고, KIS는 선택 교차검증이 됐다. 제목도 "KIS 가격 출처"에서 "가격 출처"로 바꿨다
- 2026-11-24: logic, security 리뷰 반영. KIS 전제였던 STAT-32, STAT-33 폐기와 STAT-38 신설, DB-10, STAT-26, BASE-53, GATE-23 재검토, 후속 KRX client 이슈 범위, research 키 보관 규칙 추가
