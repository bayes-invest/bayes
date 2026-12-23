# [PLAN-70] 주가 데이터 출처를 공공데이터포털로 전환

> 이슈: #70 / 브랜치: feat/70-public-data-price-source
> 요구사항: REQ-DATA-06, REQ-DATA-07, REQ-DATA-09, REQ-DATA-12, REQ-DATA-14(← 11), REQ-DATA-15(← 10), REQ-COL-27, REQ-COL-28, REQ-STAT-26, REQ-STAT-30, REQ-STAT-37, REQ-STAT-38, REQ-STAT-39, REQ-STAT-40, REQ-BASE-53, REQ-LEGAL-06, REQ-LEGAL-07

## 목표
KRX Open API가 2027-01-29에 종료되기 전에 가격, 지수, 종목 마스터의 출처를 공공데이터포털 금융위원회 API(V3)로 바꾸고, 이미 받은 KRX 데이터를 새 출처로 전부 다시 적재한다(사용자 결정 2026-12-23).

## 확인 결과 (2026-12-23 실호출)
- 주소: `https://apis.data.go.kr/1160100/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3`, `.../GetMarketIndexInfoService_V3/getStockMarketIndex_V3`. 옛 `/1160100/service/...` 주소는 HTTP 400, 코드 12
- 상장폐지 종목이 남는다. 이화전기(024810)는 2025-09-09까지 있고 09-10부터 없다. 거래정지일은 거래량 0, 대비 0
- 시작일은 2020-01-02. 가격 백필 시작일 2020-10-01을 포함한다
- 로컬 DB 적재분과 90일(매달 첫 거래일, 기업 행위가 있던 날) 234,744행의 시장, 종가, 대비, 거래량과 지수 180건이 모두 같다. KRX API와는 20일 54,211행에서 시고저, 등락률, 거래대금, 상장주식수, 이름까지 같다
- 종목 마스터: 2025-01-02(2,745종목), 2026-11-25(2,772종목)에서 KRX 종목기본정보와 시세 응답의 종목, 시장, 상장주식수, 이름이 모두 같다. 별도 종목정보 API는 필요 없다. 상장일은 없지만 지금도 저장하지 않는다
- 갱신: 포털 안내는 기준일 다음 영업일 13시 이후. 2026-12-23 18:45에 12-22분이 있고 12-23분은 없었다. 올라오는 시각은 재지 않았다
- 호출 수: 지금 포트대로 거래일 하루 4건(시장별 시세 2, 지수 2). 2020-10-01~2026-12-22 백필은 약 6,200건. 포털 표기 한도는 개발계정 10,000건
- 이용허락: 포털 페이지 표기는 "공공저작물: 출처표시(제1유형)"이고, 그 옆에 "제3자 권리 포함: 저작권 표시, 동일조건 변경허락"이 함께 붙어 있다. 공지(NOTICE_0000000005216)에는 제1유형만 적혀 있다 → D3

## 영향 범위
- 신규: `backend/src/main/java/bayes/client/publicdata/` - `PublicDataMarketDataSource`, `PublicDataProperties`, `PublicDataClientConfiguration`, `dto/`
- 삭제: `backend/src/main/java/bayes/client/krx/`와 그 테스트, 녹화 형식 응답 (D4)
- 수정: `backend/src/main/java/bayes/common/http/SecretMasking.java` - 쿼리 `serviceKey` 가리기
- 수정: `backend/src/main/java/bayes/common/error/ExternalSource.java` - `PUBLIC_DATA`
- 수정: `backend/src/main/java/bayes/domain/market/ListedStock.java` - 쓰지 않는 `listedDate` 제거
- 수정: `backend/src/main/java/bayes/app/batch/` - client import, 백필 시작일 하한, 실행 시각 주석, KRX 이름이 든 문구
- 수정: `backend/src/main/resources/application.yml`, `backend/.env.example` - `client.public-data`, `DATA_GO_KR_API_KEY`
- 수정: 통합 테스트의 `KrxStub`과 이를 쓰는 테스트, `DailyReturnsRecordedTest`
- 신규: `docs/adr/0010-public-data-price-source.md`. ADR-0008은 "일부 대체됨(→ 0010)"
- 수정: `requirements.md`, `open-questions.md`, `.claude/spec/README.md`, `rules/client.md`, `rules/stats.md`, `rules/module.md`, `DESIGN.md` 출처 행

DB 스키마와 통계 계산식은 바꾸지 않는다. 공개 범위(REQ-DATA-09)와 비상업 방침(REQ-LEGAL-07)도 그대로다.

## 구현 계획
> 의존 방향 순서.

1. **문서**: ADR-0010과 추적표. 출처(DATA-11)와 표시 문구(DATA-10)는 의미가 바뀌므로 새 ID를 받고 옛 행은 폐기한다. STAT-26, STAT-37, STAT-38, DATA-07, DATA-12, COL-28, BASE-53은 같은 ID로 필드명과 기준을 고친다
2. **common**: `SecretMasking.maskUri`가 `serviceKey` 값을 가린다. 새 출처는 인증키를 쿼리에 싣기 때문에 client보다 먼저 한다 (REQ-BASE-53)
3. **domain**: `ListedStock`에서 `listedDate` 제거. 포트 `MarketDataSource`의 메서드는 그대로 둔다 (REQ-COL-27)
4. **client**: `PublicDataMarketDataSource` (REQ-DATA-14, REQ-DATA-07, REQ-STAT-38)
   - 시세는 `basDt`, `mrktCls`로 조회하고 `clpr`, `vs`, `trqu`를 쓴다. 지수는 `idxNm`이 "코스피", "코스닥"인 행의 `clpr`
   - 종목 목록은 같은 시세 응답의 `srtnCd`, `itmsNm`, `mrktCtg`, `lstgStCnt`로 만든다
   - `totalCount`와 받은 행 수가 다르면 응답 해석 실패로 올린다. 일부만 받은 날이 정상 적재로 남지 않게 한다
   - 소수는 `.54`, `-.55`처럼 앞의 0이 없을 수 있어 숫자 형식 검사에서 받아들인다
   - 인증키는 Decoding 키를 받아 쿼리 값으로 한 번만 인코딩한다(`+`, `/`, `=` 포함)
   - 오류는 HTTP 상태와 본문 코드 둘 다 본다. 코드는 포털 명세에 있는 것만 매핑한다(12 서비스 없음, 20 권한, 22 하루 한도, 23 초당 한도). 나머지 코드는 구현 때 명세에서 확인한다
   - 재시도, 초당 제한, 하루 상한(기본 9,000)은 지금 KRX client와 같은 구조
5. **batch**: `PriceBackfillJobParametersValidator`의 from 하한을 2010-01-04에서 2020-01-02로 바꾼다 (REQ-STAT-30). `dailyStatJob`, `stockMasterJob`의 실행 시각 (REQ-STAT-26, REQ-COL-28, D1)
6. **재적재** (로컬 DB, 코드 머지 전): 방법은 D5
   - 순서: 가격 백필 → 옛 적재분과 전 행 비교 → 종목 마스터 → `eventReturnJob`, `typeStatJob` → 유형 통계를 전환 전과 비교
   - 비교 결과(행 수, 차이 건수)를 추적표에 남긴다. 차이가 있으면 멈추고 원인을 보고한다
   - GATE-10 측정이 같은 DB를 쓰므로 측정 중에는 돌리지 않는다
7. **열린 질문**: OQ-23 갱신(D3). 수익화 검토는 OQ-25로 신설한다. 내용은 이슈에 적힌 대로 "공개 후 광고부터 검토, 유료화는 유사투자자문업 신고 여부(REQ-LEGAL-06) 확인 뒤"이고, 그때까지 REQ-LEGAL-07을 유지한다. Vercel Hobby의 비상업 조건(ADR-0009)도 함께 적는다

테스트 응답 파일은 #58처럼 실제 형식에 합성 값을 넣는다. 레포가 공개이고 D3이 정리되지 않았기 때문이다.

## 결정 필요
> 2026-12-23 사용자 결정: D1~D5 모두 추천안(A)
- [x] D1. 일일 적재 시각 - A. 평일 18:00에 전 평일분 / B. 지금처럼 06:30에 돌리고 기준일을 하루 더 앞(전전 평일)으로. 추천 A: 안내된 13시에서 5시간 여유가 있고 통계가 하루 더 늦지 않다. 늦게 올라온 날은 최근 평일 5개 재적재가 메운다. B는 공시가 몰리는 시간(07~20시)을 피하지만 통계가 하루 늦다
- [x] D2. 출처 문구 (OQ 없음, REQ-DATA-10) - A. "주가 데이터: 금융위원회 주식시세정보, 지수시세정보 (공공데이터포털, 공공누리 제1유형)"에 포털 링크 / B. 공공누리 예시 문장 전체. 추천 A: 기관명, 저작물명, 유형, 링크를 담고 통계 카드 한 줄에 들어간다. 공공누리는 온라인에서 가능하면 링크를 요구한다
- [x] D3. 집계 통계 공개 (OQ-23) - A. 열어 두고 금융위원회 금융공공데이터팀에 "동일조건 변경허락이 집계 통계에도 적용되는지, 출처표시만으로 공개해도 되는지" 문의 / B. 제1유형 공지를 근거로 바로 해결 처리. 추천 A: 페이지에 두 조건이 함께 표시돼 있어 문구만으로 판단할 수 없다. 개발은 기다리지 않고, 공개 전까지만 답을 받으면 된다
- [x] D4. KRX client 코드 - A. 이 이슈에서 삭제 / B. 종료일까지 예비로 남김. 추천 A: 값이 같은 것을 확인했고 종료 뒤에는 쓸 수 없다. 필요하면 Git 이력에서 되살린다
- [x] D5. 재적재 방법 - A. 기존 가격, 지수 테이블을 백업으로 옮기고 빈 테이블에 새로 적재한 뒤, 전 행 비교가 끝나면 백업 삭제 / B. 기존 행 위에 덮어쓰기. 추천 A: KRX에서 받은 행이 남지 않는 것이 확실하고 전체 기간을 비교할 수 있다. 백업 삭제는 되돌릴 수 없으므로 그때 다시 확인받는다

## 검증

> 먼저 테스트 확인: 완료 (2026-12-23)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-BASE-53 | 단위 | 먼저 | `backend/src/test/java/bayes/common/http/SecretMaskingTest.java` | 쿼리 맨 앞, 중간, 끝의 `serviceKey`를 가린다. 대소문자가 달라도 가린다. 인코딩된 값(`%2B`, `%3D`)도 끝까지 가린다. `serviceKeys`처럼 이름이 다른 쿼리는 그대로 |
| REQ-STAT-30, REQ-DATA-14 | 단위 | 먼저 | `backend/src/test/java/bayes/app/batch/price/PriceBackfillJobParametersValidatorTest.java` | from 2020-01-02 허용, 2020-01-01 거절. 나머지 기존 경계 유지 |
| REQ-BASE-53, REQ-STAT-38 | 단위 | 나중 | `backend/src/test/java/bayes/client/publicdata/PublicDataPropertiesTest.java` | 문자열로 바꿔도 키가 안 보인다. 빈 키, 원격 http 주소 거절. 상한 0 거절, 1 허용 |
| REQ-DATA-14, REQ-DATA-07, REQ-STAT-37 | 계약 | 나중 | `backend/src/test/java/bayes/client/publicdata/PublicDataMarketDataSourceContractTest.java` | 필드 매핑, 분할일 대비, 거래정지 거래량 0, 폐지 종목 없음, 빈 응답, 다른 시장 행과 형식 오류 행 건너뜀, 코스피와 코스닥 지수, `.54` 형식, 특수문자가 든 키의 인코딩 |
| REQ-DATA-14 | 계약 | 나중 | 위와 같음 | `totalCount`보다 행이 적으면 실패. HTTP 400과 200 본문의 오류 코드 매핑, 응답 원문과 키가 예외 메시지에 없음 |
| REQ-STAT-38 | 계약 | 나중 | 위와 같음 | 상한번째 호출은 보내고 넘으면 보내지 않음. 재시도도 호출 수에 포함 |
| REQ-COL-27, REQ-COL-28 | 배치 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/master/StockMasterJobIntegrationTest.java` | 시세 응답으로 마스터 갱신, 다시 실행해도 같다 |
| REQ-STAT-26, REQ-STAT-29 | 배치 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/price/DailyPriceJobIntegrationTest.java` | 새 응답으로 지수 → 종목 순 호출, 비거래일은 종목 호출 없음, 재실행 멱등 |
| REQ-DATA-12, REQ-STAT-34 | 배치 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/price/PriceBackfillJobIntegrationTest.java` | 폐지 종목이 들어간다. 하루 상한에서 멈추고 이어서 끝까지 |
| REQ-DATA-14 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/BatchApplicationIntegrationTest.java` | 배치 앱의 `MarketDataSource`가 새 구현 하나다 |
| REQ-DATA-14, REQ-STAT-36 | 수동 | - | 추적표 | 재적재 전후 가격, 지수 전 행과 유형 통계 비교 결과 |
| REQ-STAT-26 | 수동 | - | 추적표 | 평일에 자료가 올라오는 시각 측정 |

## Deviation Log
- 추적표: 새 ID를 먼저 테스트의 태그가 가리키도록 REQ-DATA-14, REQ-DATA-15 신설과 REQ-DATA-10, REQ-DATA-11 폐기, REQ-BASE-53 문구를 구현 전에 반영했다
- `SecretMasking`의 KRX `AUTH_KEY` 가리기와 그 테스트는 남긴다 - 이유: 지워서 얻는 것이 없고, 남은 스크립트나 설정에서 키가 로그에 새는 것을 막는다
- `application.yml` `price-load.daily-window`: 5 → 10 - 이유: 포털은 다음 영업일에 올려 평일 공휴일이 5일 이어지면 연휴 직전 거래일이 창에서 빠진다. 로직 리뷰 지적, 사용자 결정 2026-12-23
- `.claude/hooks/block-dangerous-commands.sh`: `DATA_GO_KR_`, `KRX_` 환경변수 출력 차단 추가 - 이유: 새 키 이름이 차단 목록에 없었다. 보안 리뷰 지적, 사용자 승인 2026-12-23
- 재적재: `~/.bayes/bayes.jar` 대신 `bayes-70.jar`를 따로 만들어 돌렸다 - 이유: `bayes.jar`는 GATE-10 측정용으로 해시가 고정돼 있다
