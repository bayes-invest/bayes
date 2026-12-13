# KRX Open API 테스트 응답

## 합성 응답 (#58)

레포 공개 전환에 맞춰 #41, #46에서 녹화한 실제 응답을 같은 형식의 합성 응답으로 바꿨다. 실제 시세를 레포에 두면 KRX Open API 약관 제11조 ②(제3자 제공 금지)와 REQ-DATA-09(원시세 비공개)에 어긋날 수 있기 때문이다.

- 실제 응답 그대로인 것: 종목코드(`ISU_CD`, `ISU_SRT_CD`), 종목명, 날짜, 시장 구분, 소속부, 액면가, 상장일, 지수명, 필드 구성과 문자열 형식
- 지어낸 값: 종가, 전일대비, 등락률, 시가, 고가, 저가, 거래량, 거래대금, 시가총액, 상장주식수, 지수 값
- 행 안의 산식은 지킨다: `FLUC_RT = CMPPREVDD_PRC / (TDD_CLSPRC - CMPPREVDD_PRC) × 100`(소수 둘째 자리, REQ-STAT-37), `MKTCAP = TDD_CLSPRC × LIST_SHRS`. 거래대금은 거래량 × 그날 시가, 고가, 저가, 종가 평균이다
- 같은 종목의 상장주식수는 같은 시기 파일끼리 같다(005930, 024810, 060310, 095570의 2025-01-02 행과 종목기본정보)
- 실제 시세가 아니므로 테스트 밖에서 쓰지 않는다

요청은 `GET https://data-dbg.krx.co.kr/svc/apis/{api}?basDd={yyyyMMdd}`, 헤더 `AUTH_KEY`다.

| 파일 | api | 종목 | 사례와 관계 |
|---|---|---|---|
| `stk_bydd_trd/20250102-normal.json` | `sto/stk_bydd_trd` | 095570, 005930 | 일별매매정보 필드와 형식 (REQ-PRE-06) |
| `stk_bydd_trd/20210415-split.json` | `sto/stk_bydd_trd` | 035720 카카오, 005930 | 5:1 분할. 기준가 102,500원 = 직전 종가 512,000원 / 5(이론 102,400원)를 호가단위로 맞춘 값 (REQ-STAT-37) |
| `stk_bydd_trd/20210208-bonus-rights-issue.json` | `sto/stk_bydd_trd` | 112610 씨에스윈드 | 유무상증자 권리락. 직전 종가 152,000원, 기준가 76,100원(비율 1.9974) |
| `stk_bydd_trd/20210125-rights-issue.json` | `sto/stk_bydd_trd` | 003490 대한항공 | 유상증자 권리락. 직전 종가 41,250원, 기준가 31,950원(비율 1.2911) |
| `stk_bydd_trd/20210115-capital-reduction-relist.json` | `sto/stk_bydd_trd` | 020560 아시아나항공 | 3:1 감자 재상장. 직전 종가 3,875원(이론 11,625원), 기준가 = 시가 16,350원 (REQ-STAT-39) |
| `stk_bydd_trd/20210521-spin-off-relist.json` | `sto/stk_bydd_trd` | 007700 F&F홀딩스 | 인적분할 재상장. 기준가 = 시가 74,000원, 종가 51,800원(-30%) (REQ-STAT-39) |
| `ksq_bydd_trd/20240126-before-kospi-transfer.json` | `sto/ksq_bydd_trd` | 066970 엘앤에프 | 유가 이전 전 마지막 코스닥 거래일. 종가 132,700원 |
| `stk_bydd_trd/20240129-kosdaq-to-kospi.json` | `sto/stk_bydd_trd` | 066970 엘앤에프 | 유가 이전 첫날. 기준가 132,700원 = 코스닥 마지막 종가라 수익률이 이어진다 |
| `stk_bydd_trd/20220127-new-listing-before-2023-reform.json` | `sto/stk_bydd_trd` | 373220 LG에너지솔루션 | 상장 첫날. 기준가 412,000원 = 시초가(공모가 210,000원 아님) |
| `stk_bydd_trd/20231005-new-listing-after-2023-reform.json` | `sto/stk_bydd_trd` | 454910 두산로보틱스 | 상장 첫날. 기준가 18,500원 = 공모가 |
| `stk_bydd_trd/20250730-halted.json` | `sto/stk_bydd_trd` | 049770 동원F&B | 거래정지 중. 행이 남고 거래량 0, 전일대비 0, 시고저 0 |
| `stk_bydd_trd/20261124-same-day-empty.json` | `sto/stk_bydd_trd` | 005930 | 당일분 요청. 빈 `OutBlock_1` (REQ-STAT-26). 시세가 없어 실제 응답 그대로 |
| `knx_bydd_trd/20210812-before-transfer.json` | `sto/knx_bydd_trd` | 058970 엠로 | 코스닥 이전 전날. `MKT_NM` KONEX (OQ-22). 종가 18,450원 |
| `ksq_bydd_trd/20210813-after-transfer.json` | `sto/ksq_bydd_trd` | 058970 엠로 | 이전 첫날. `MKT_NM` KOSDAQ, 기준가 = 시가 23,900원(코넥스 종가 18,450원과 이어지지 않음) |
| `ksq_bydd_trd/20250909-delisting-last-day.json` | `sto/ksq_bydd_trd` | 024810 이화전기 | 정리매매 마지막 날 (REQ-DATA-06) |
| `ksq_bydd_trd/20250910-after-delisting.json` | `sto/ksq_bydd_trd` | 060310 | 폐지 다음 날. 024810은 없고 060310만 있다 |
| `kospi_dd_trd/20250102.json` | `idx/kospi_dd_trd` | 코스피 (외국주포함), 코스피, 코스피 200 | 지수 일별시세 필드 (REQ-DATA-07). "(외국주포함)" 행은 값이 비어 있다 |
| `kosdaq_dd_trd/20250102.json` | `idx/kosdaq_dd_trd` | 코스닥 (외국주포함), 코스닥 | 지수 일별시세 필드 |
| `stk_isu_base_info/20250102.json` | `sto/stk_isu_base_info` | 095570, 005930 | 종목기본정보 필드. `ISU_CD`는 표준코드, `ISU_SRT_CD`가 단축코드 (#44) |
| `ksq_bydd_trd/20250102-normal.json` | `sto/ksq_bydd_trd` | 060310 3S, 024810 이화전기 | 코스닥 일별매매정보. 024810은 거래정지 중이라 거래량 0 (#46 dailyPriceJob) |
| `ksq_isu_base_info/20250102.json` | `sto/ksq_isu_base_info` | 060310, 024810 | 코스닥 종목기본정보 (#46 stockMasterJob) |
| `stk_bydd_trd/20250909-normal.json`, `20250910-normal.json` | `sto/stk_bydd_trd` | 005930 | 이화전기 폐지 앞뒤 날의 유가 행. 10일 기준가 = 9일 종가 (#46 가격 백필) |
| `kospi_dd_trd/20250909.json`, `20250910.json` | `idx/kospi_dd_trd` | 코스피 (외국주포함), 코스피 | 같은 날 코스피 지수 (#46) |
| `kosdaq_dd_trd/20250909.json`, `20250910.json` | `idx/kosdaq_dd_trd` | 코스닥 (외국주포함), 코스닥 | 같은 날 코스닥 지수 (#46) |
| `error/401-no-key.json` | `sto/stk_bydd_trd` | - | 키 없이 요청. HTTP 401. 시세가 없어 실제 응답 그대로 |
| `error/401-api-not-approved.json` | `sto/stk_bydd_trd` | - | 유효한 키, API 이용 승인 전. HTTP 401. 시세가 없어 실제 응답 그대로 |

실제 응답에서 확인한 형식 (#41, #46). 합성 응답도 이 형식을 따른다:

- 값은 모두 문자열이다. 숫자에 쉼표가 없고, 거래정지일 시가, 고가, 저가는 "0"이다
- 일별매매정보 `ISU_CD`는 6자리 단축코드이고, 종목기본정보 `ISU_CD`는 12자리 표준코드다(단축코드는 `ISU_SRT_CD`)
- 비거래일, 당일, 2010-01-04 전 날짜는 오류가 아니라 200과 `{"OutBlock_1":[]}`다
- 오류는 `{"respMsg", "respCode"}`다. 키가 없으면 "Unauthorized Key", 키는 맞는데 그 API 승인이 없으면 "Unauthorized API Call"이고, 둘 다 HTTP 401이다
- 지수 응답의 "코스피 (외국주포함)", "코스닥 (외국주포함)" 행은 종가, 전일대비, 등락률이 빈 문자열이다

## 새 응답을 추가할 때

- `research/krx/krx_probe.py record`로 받은 실제 응답은 gitignore한 `research/krx/recordings/`에만 둔다. 커밋하지 않는다
- 테스트에 넣을 응답은 실제 응답의 형식과 사례 관계만 따르고, 위 "지어낸 값" 필드는 새로 지어 쓴다. 원본 값과 겹치지 않는지 확인한다

계약 테스트(`KrxMarketDataSourceContractTest`), 단위 테스트(`DailyReturnsRecordedTest`), 배치 통합 테스트(`src/integrationTest/java/bayes/app/batch/KrxStub.java`)가 쓴다.
