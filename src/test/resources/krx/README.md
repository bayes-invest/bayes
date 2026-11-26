# KRX Open API 테스트 응답

## 실제 녹화 (#41)

`research/krx/krx_probe.py record`로 하루치 응답에서 종목만 골라 저장했다. 행 내용은 응답 그대로이고 바꾸지 않았다.
인증키는 요청 헤더(`AUTH_KEY`)에만 들어가고 응답 본문에는 들어가지 않는다. 저장 전에 키 문자열과 40자리 키 형태 문자열이 없는지 확인했다.

요청은 `GET https://data-dbg.krx.co.kr/svc/apis/{api}?basDd={yyyyMMdd}`, 헤더 `AUTH_KEY`다.

| 파일 | api | 종목 | 근거로 쓰는 내용 |
|---|---|---|---|
| `stk_bydd_trd/20250102-normal.json` | `sto/stk_bydd_trd` | 095570, 005930 | 일별매매정보 필드와 형식 (REQ-PRE-06) |
| `stk_bydd_trd/20210415-split.json` | `sto/stk_bydd_trd` | 035720 카카오, 005930 | 5:1 분할. 기준가 112,000원 = 직전 종가 558,000원 / 5를 호가단위로 맞춘 값 (REQ-STAT-37) |
| `stk_bydd_trd/20210208-bonus-rights-issue.json` | `sto/stk_bydd_trd` | 112610 씨에스윈드 | 유무상증자 권리락(DART 2020-11-20 유무상증자결정). 직전 종가 169,500원, 기준가 84,800원 |
| `stk_bydd_trd/20210125-rights-issue.json` | `sto/stk_bydd_trd` | 003490 대한항공 | 유상증자 권리락(DART 2020-11-16 유상증자결정). 직전 종가 34,950원, 기준가 27,100원 |
| `stk_bydd_trd/20210115-capital-reduction-relist.json` | `sto/stk_bydd_trd` | 020560 아시아나항공 | 3:1 감자 재상장(DART 2020-11-03 감자결정). 직전 종가 4,210원(이론 12,630원), 기준가 = 시가 18,000원 (REQ-STAT-39) |
| `stk_bydd_trd/20210521-spin-off-relist.json` | `sto/stk_bydd_trd` | 007700 F&F홀딩스 | 인적분할 재상장(DART 2020-11-20 회사분할결정). 기준가 = 시가 90,000원, 종가 63,000원(−30%) (REQ-STAT-39) |
| `ksq_bydd_trd/20240126-before-kospi-transfer.json` | `sto/ksq_bydd_trd` | 066970 엘앤에프 | 유가 이전 전 마지막 코스닥 거래일. 종가 159,400원 |
| `stk_bydd_trd/20240129-kosdaq-to-kospi.json` | `sto/stk_bydd_trd` | 066970 엘앤에프 | 유가 이전 첫날. 기준가 159,400원 = 코스닥 마지막 종가라 수익률이 이어진다 |
| `stk_bydd_trd/20220127-new-listing-before-2023-reform.json` | `sto/stk_bydd_trd` | 373220 LG에너지솔루션 | 상장 첫날. 기준가 597,000원 = 시초가(공모가 300,000원 아님) |
| `stk_bydd_trd/20231005-new-listing-after-2023-reform.json` | `sto/stk_bydd_trd` | 454910 두산로보틱스 | 상장 첫날. 기준가 26,000원 = 공모가 |
| `stk_bydd_trd/20250730-halted.json` | `sto/stk_bydd_trd` | 049770 동원F&B | 거래정지 중. 행이 남고 거래량 0, 전일대비 0, 시고저 0 |
| `stk_bydd_trd/20261124-same-day-empty.json` | `sto/stk_bydd_trd` | 005930 | 2026-11-24 22:41에 당일분 요청. 빈 `OutBlock_1` (REQ-STAT-26) |
| `knx_bydd_trd/20210812-before-transfer.json` | `sto/knx_bydd_trd` | 058970 엠로 | 코스닥 이전 전날. `MKT_NM` KONEX (OQ-22) |
| `ksq_bydd_trd/20210813-after-transfer.json` | `sto/ksq_bydd_trd` | 058970 엠로 | 이전 첫날. `MKT_NM` KOSDAQ, 기준가 32,700원(코넥스 종가 26,000원과 이어지지 않음) |
| `ksq_bydd_trd/20250909-delisting-last-day.json` | `sto/ksq_bydd_trd` | 024810 이화전기 | 정리매매 마지막 날 (REQ-DATA-06) |
| `ksq_bydd_trd/20250910-after-delisting.json` | `sto/ksq_bydd_trd` | 024810, 060310 | 폐지 다음 날. 024810은 없고 060310만 있다 |
| `kospi_dd_trd/20250102.json` | `idx/kospi_dd_trd` | 코스피 (외국주포함), 코스피, 코스피 200 | 지수 일별시세 필드 (REQ-DATA-07). "(외국주포함)" 행은 값이 비어 있다 |
| `kosdaq_dd_trd/20250102.json` | `idx/kosdaq_dd_trd` | 코스닥 (외국주포함), 코스닥 | 지수 일별시세 필드 |
| `stk_isu_base_info/20250102.json` | `sto/stk_isu_base_info` | 095570, 005930 | 종목기본정보 필드. `ISU_CD`는 표준코드, `ISU_SRT_CD`가 단축코드 (#44) |
| `ksq_bydd_trd/20250102-normal.json` | `sto/ksq_bydd_trd` | 060310 3S, 024810 이화전기 | 코스닥 일별매매정보. 024810은 거래정지 중이라 거래량 0 (#46 dailyPriceJob) |
| `ksq_isu_base_info/20250102.json` | `sto/ksq_isu_base_info` | 060310, 024810 | 코스닥 종목기본정보 (#46 stockMasterJob) |
| `stk_bydd_trd/20250909-normal.json`, `20250910-normal.json` | `sto/stk_bydd_trd` | 005930 | 이화전기 폐지 앞뒤 날의 유가 행 (#46 가격 백필) |
| `kospi_dd_trd/20250909.json`, `20250910.json` | `idx/kospi_dd_trd` | 코스피 (외국주포함), 코스피 | 같은 날 코스피 지수 (#46) |
| `kosdaq_dd_trd/20250909.json`, `20250910.json` | `idx/kosdaq_dd_trd` | 코스닥 (외국주포함), 코스닥 | 같은 날 코스닥 지수 (#46) |
| `error/401-no-key.json` | `sto/stk_bydd_trd` | - | 키 없이 요청. HTTP 401 |
| `error/401-api-not-approved.json` | `sto/stk_bydd_trd` | - | 유효한 키, API 이용 승인 전. HTTP 401 |

녹화로 알게 된 응답의 특징:

- 값은 모두 문자열이다. 숫자에 쉼표가 없고, 거래정지일 시가, 고가, 저가는 "0"이다
- 일별매매정보 `ISU_CD`는 6자리 단축코드이고, 종목기본정보 `ISU_CD`는 12자리 표준코드다(단축코드는 `ISU_SRT_CD`)
- 비거래일, 당일, 2010-01-04 전 날짜는 오류가 아니라 200과 `{"OutBlock_1":[]}`다
- 오류는 `{"respMsg", "respCode"}`다. 키가 없으면 "Unauthorized Key", 키는 맞는데 그 API 승인이 없으면 "Unauthorized API Call"이고, 둘 다 HTTP 401이다
- 지수 응답의 "코스피 (외국주포함)", "코스닥 (외국주포함)" 행은 종가, 전일대비, 등락률이 빈 문자열이다

계약 테스트는 KRX client 이슈에서 쓴다. #46 녹화(2026-11-26)도 같은 `record` 명령으로 받았고, 배치 통합 테스트(`src/integrationTest/java/bayes/app/batch/KrxStub.java`)가 쓴다.
