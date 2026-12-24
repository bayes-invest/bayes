# 공공데이터포털 테스트 응답

금융위원회 주식시세정보, 지수시세정보(V3)의 응답 형식이다. 형식은 2026-12-23 실호출로 확인했다 (#70).

- **합성 응답**: `stock/`, `index/`. 종목코드, 종목명, 날짜, 시장 구분, 지수명은 실제와 같고 가격, 거래량, 상장주식수, 지수 값은 지어낸 값이다(#58에서 만든 값을 형식만 바꿨다). 레포가 공개이고 이용 조건 확인(OQ-23)이 남아 실제 시세를 두지 않는다. 테스트 밖에서 쓰지 않는다
- **실제 응답 그대로**: `empty.json`(비거래일, 아직 올라오지 않은 날. `numOfRows`만 다르다), `error/`. 시세와 인증 값이 없다

- **실제 응답 그대로**: `holiday/`. 한국천문연구원 특일 정보 `GET /B090041/openapi/service/SpcdeInfoService/getRestDeInfo`(쿼리 `solYear`, `_type=json`), 2026-12-24 조회(#81). `empty.json`은 아직 올라오지 않은 2040년이다. 0건이면 `items`가 빈 문자열이다. 인증 값이 없다

아래는 시세 서비스다. 요청은 `GET https://apis.data.go.kr/1160100/{서비스}`이고 인증키는 쿼리 `serviceKey`다.

| 폴더 | 서비스 | 거르는 쿼리 |
|---|---|---|
| `stock/{시장}-*.json` | `GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3` | `basDt`, `mrktCls` |
| `index/{시장}-*.json` | `GetMarketIndexInfoService_V3/getStockMarketIndex_V3` | `basDt`, `idxNm`(코스피, 코스닥) |

형식:

- 값은 모두 문자열이고 쉼표가 없다. 소수는 앞의 0과 끝의 0이 없다(`.39`, `-.5`)
- 행 안의 산식: `fltRt = vs / (clpr - vs) × 100`(소수 둘째 자리, REQ-STAT-37), `mrktTotAmt = clpr × lstgStCnt`
- 거래정지일은 행이 남고 거래량, 대비, 시고저가 "0"이다
- 비거래일, 아직 올라오지 않은 날, 2020-01-02 전은 200과 `totalCount` 0이다
- 오류는 4xx와 `OpenAPI_ServiceResponse.cmmMsgHeader.returnReasonCode`다. 코드표는 아래(포털 데이터 페이지 명세, 2026-12-23 확인)

| 코드 | 뜻 | 처리 |
|---|---|---|
| 01 | APPLICATION_ERROR, 서비스 내부 오류 | 재시도 |
| 04 | HTTP_ERROR, 기관 응답 실패 | 재시도 |
| 05 | SERVICETIMEOUT_ERROR | 재시도 |
| 10 | INVALID_REQUEST_PARAMETER | 응답 오류 |
| 12 | NO_OPENAPI_SERVICE, 없거나 폐기된 서비스 | 응답 오류 |
| 20 | 키 없음, 접근 거부 | 인증 실패 |
| 22 | 하루 한도 초과 | 한도 초과, 재시도 안 함 |
| 23 | 초당 한도 초과 | 재시도 |
| 29 | 차단된 IP | 인증 실패 |
| 30 | 등록되지 않은 키 | 인증 실패 |
| 31 | 만료된 키 | 인증 실패 |

표에 없는 코드는 응답 오류다. HTTP 5xx에 붙어 오면 일시 장애로 보고 재시도한다. 22, 23이 어떤 HTTP 상태로 오는지는 확인하지 못했다

| 파일 | 종목 | 사례 |
|---|---|---|
| `stock/kospi-20250102-normal.json` | 095570, 005930 | 평범한 날 |
| `stock/kosdaq-20250102-normal.json` | 060310 3S, 024810 이화전기 | 024810은 거래정지 중이라 거래량 0 |
| `stock/kospi-20210415-split.json` | 035720 카카오, 005930 | 5:1 분할. 기준가 102,500원 = 직전 종가 512,000원 / 5를 호가단위로 맞춘 값 (REQ-STAT-37) |
| `stock/kospi-20210208-bonus-rights-issue.json` | 112610 씨에스윈드 | 유무상증자 권리락. 직전 종가 152,000원, 기준가 76,100원 |
| `stock/kospi-20210125-rights-issue.json` | 003490 대한항공 | 유상증자 권리락. 직전 종가 41,250원, 기준가 31,950원 |
| `stock/kospi-20210115-capital-reduction-relist.json` | 020560 아시아나항공 | 3:1 감자 재상장. 직전 종가 3,875원, 기준가 = 시가 16,350원 (REQ-STAT-39) |
| `stock/kospi-20210521-spin-off-relist.json` | 007700 F&F홀딩스 | 인적분할 재상장. 기준가 = 시가 74,000원 (REQ-STAT-39) |
| `stock/kosdaq-20240126-before-kospi-transfer.json`, `stock/kospi-20240129-kosdaq-to-kospi.json` | 066970 엘앤에프 | 유가 이전 앞뒤. 기준가가 코스닥 마지막 종가라 수익률이 이어진다 |
| `stock/konex-20210812-before-transfer.json`, `stock/kosdaq-20210813-after-transfer.json` | 058970 엠로 | 코스닥 이전 앞뒤. 기준가가 이어지지 않는다 |
| `stock/kospi-20220127-new-listing-before-2023-reform.json` | 373220 LG에너지솔루션 | 상장 첫날. 기준가 = 시초가 |
| `stock/kospi-20231005-new-listing-after-2023-reform.json` | 454910 두산로보틱스 | 상장 첫날. 기준가 = 공모가 |
| `stock/kospi-20250730-halted.json` | 049770 동원F&B | 거래정지 중 |
| `stock/kosdaq-20250909-delisting-last-day.json`, `stock/kosdaq-20250910-after-delisting.json` | 024810 / 060310 | 이화전기 정리매매 마지막 날과 다음 날 (REQ-DATA-06) |
| `stock/kospi-20250909-normal.json`, `stock/kospi-20250910-normal.json` | 005930 | 같은 이틀의 유가 행 |

쓰는 곳: `PublicDataMarketDataSourceContractTest`, `DailyReturnsRecordedTest`, 배치 통합 테스트의 `PublicDataStub`.
