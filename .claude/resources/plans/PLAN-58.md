# [PLAN-58] KRX 녹화 응답을 합성 응답으로 교체

> 이슈: #58 / 브랜치: test/58-synthetic-krx-fixtures
> 요구사항: REQ-DATA-09, REQ-COL-27, REQ-COL-28, REQ-DATA-07, REQ-DATA-08, REQ-DATA-11, REQ-DATA-12, REQ-DB-10, REQ-STAT-26, REQ-STAT-27, REQ-STAT-28, REQ-STAT-29, REQ-STAT-30, REQ-STAT-34, REQ-STAT-35, REQ-STAT-37, REQ-STAT-38

## 목표
레포 공개 전환 전에 `src/test/resources/krx/`의 KRX 실제 시세 응답을 같은 형식의 합성 응답으로 바꾼다(REQ-DATA-09, KRX Open API 약관 제11조 ②).
테스트가 근거로 쓰는 사례의 관계와 응답 형식은 유지하고, 메인 코드와 요구사항은 바꾸지 않는다.

## 영향 범위
- 수정: `src/test/resources/krx/**/*.json` 26개 - 숫자 필드를 지어낸 값으로. 오류 응답 2개(`error/`)와 당일 빈 응답 1개(`20261124-same-day-empty.json`)는 시세가 없어 그대로
- 수정: `src/test/resources/krx/README.md` - "실제 녹화" 설명을 "합성 응답과 사례 관계"로
- 수정: `src/test/java/bayes/client/krx/KrxMarketDataSourceContractTest.java`, `src/test/java/bayes/domain/stats/DailyReturnsRecordedTest.java` - 기대 숫자
- 수정: `src/integrationTest/java/bayes/app/batch/master/StockMasterJobIntegrationTest.java`, `price/DailyPriceJobIntegrationTest.java`, `price/PriceBackfillJobIntegrationTest.java` - 기대 숫자와 `replace` 대상 문자열
- 수정: `research/krx/krx_probe.py` - 실제 녹화는 gitignore한 `research/krx/recordings/`에 저장한다는 안내
- 수정: `.gitignore` - `research/krx/recordings/`
- 변경 없음: `src/main/**`, `DailyStatJobIntegrationTest`(숫자를 보지 않는다), 추적표 REQ 행과 상태

## 구현 계획
> 메인 코드가 없어 의존 방향 대신 작업 순서로 적는다.

1. **합성 규칙** (REQ-DATA-09): 종목코드, 표준코드, 종목명, 날짜, 시장 구분, 필드 구성과 문자열 형식(쉼표 없음, 정지일 시고저 `"0"`, 빈 값 `""`)은 유지한다.
   가격, 전일대비, 등락률, 시고저, 거래량, 거래대금, 시가총액, 상장주식수, 지수 값은 지어낸 값으로 바꾼다. 행 안의 산식은 지킨다:
   `FLUC_RT = 전일대비 / (종가 - 전일대비) × 100`(소수 둘째 자리, REQ-STAT-37), `MKTCAP = 종가 × LIST_SHRS`, 거래대금은 거래량 × 종가 근처
2. **사례 관계 유지** (REQ-STAT-35, REQ-STAT-37, REQ-STAT-38, REQ-DATA-11, REQ-DATA-12): README 표의 관계를 합성 값으로 다시 맞춘다
   - 5:1 분할: 기준가(종가 - 전일대비) = 직전 종가 / 5를 호가단위로 맞춘 값
   - 유무상증자, 유상증자 권리락: 원주가 종가끼리 나누면 하락, 기준가로 계산한 수익률은 -30% 초과이고 `FLUC_RT`와 맞음
   - 감자 재상장, 인적분할 재상장: 기준가 = 시가, 이론가와 다름. 인적분할 종가는 기준가 대비 -30%
   - 코스닥에서 유가 이전: 이전 첫날 기준가 = 코스닥 마지막 종가 (두 파일에 걸친 관계)
   - 코넥스에서 코스닥 이전: `MKT_NM` KONEX, KOSDAQ. 이전 첫날 기준가가 코넥스 종가와 이어지지 않음
   - 상장 첫날: 2023-06-26 전 기준가 = 시초가(공모가와 다름), 뒤 기준가 = 공모가
   - 거래정지: 거래량 0, 전일대비 0, 시고저 `"0"`
   - 정리매매 마지막 날과 다음 날: 다음 날 응답에 그 종목 행이 없음
   - 지수: "(외국주포함)" 행은 종가, 전일대비, 등락률이 빈 문자열
3. **테스트 기대값 갱신** (각 테스트의 기존 태그): 기대 숫자와 `replace` 대상 문자열만 바꾸고, 검증하는 성질과 시나리오는 바꾸지 않는다
4. **README와 probe 안내** (REQ-DATA-09): README는 합성 응답임을 밝히고 사례 관계 표를 합성 값으로 다시 쓴다. `krx_probe.py record`의 안내를 바꾸고 녹화 저장 위치를 gitignore한다

## 결정 필요
- [x] D1. 합성 방식 - (A) 종목코드, 종목명, 날짜는 두고 숫자만 지어낸 값 / (B) 종목까지 가상 종목으로 / (C) 실제 값을 일정 비율로 변환. 추천 (A). 종목과 사건 날짜는 공시로도 확인되는 공개 사실이고, README의 사례 근거(DART 공시)와 연결이 남는다. (C)는 실제 시세에서 파생된 값이라 목적에 맞지 않는다 (OQ-23 관련). 결정: (A)
- [x] D2. 확인받은 기존 테스트의 기대 숫자 변경 - 검증하는 성질과 시나리오는 그대로 두고 숫자만 합성 값에 맞춘다. `test.md`에 따라 사용자 승인을 받는다. 결정: 승인(2026-12-13)
- [x] D3. 추적표 근거 문장 속 실제 가격 (REQ-STAT-37, REQ-STAT-39의 기준가, 이론가 인용) - (A) 그대로 둔다 / (B) 숫자를 빼고 관계만 남긴다. 추천 (A). 개별 사건의 기준가 몇 개를 결정 근거로 인용한 것이고, 공개 문제의 핵심은 행 단위 응답 데이터다 (OQ-23 관련). 결정: (A)

## 검증

> 먼저 테스트 확인: 해당 없음 (새 로직이 없어 먼저 쓸 테스트가 없다. `write-test`(먼저)를 건너뛰고 구현 뒤 전체를 돌린다)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-35, REQ-STAT-37 | 단위 | 나중 | `src/test/java/bayes/domain/stats/DailyReturnsRecordedTest.java` | 합성 권리락 행 2개에서 기준가 수익률이 -30% 초과이고 `FLUC_RT`와 맞음, 원주가 종가끼리는 하락 |
| REQ-DATA-11, REQ-DATA-07, REQ-STAT-38 | 계약 | 나중 | `src/test/java/bayes/client/krx/KrxMarketDataSourceContractTest.java` | 합성 응답의 필드 해석, 분할, 시장 이전, 정지, 상장 첫날, 빈 응답, 오류 응답 |
| REQ-COL-28, REQ-COL-27, REQ-DATA-08, REQ-STAT-29, REQ-DATA-12 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/master/StockMasterJobIntegrationTest.java` | 합성 종목기본정보로 마스터 적재, 재실행 결과 동일, 상장주식수 `-` 처리 |
| REQ-STAT-26, REQ-DB-10, REQ-STAT-29, REQ-STAT-28, REQ-DATA-07 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/price/DailyPriceJobIntegrationTest.java` | 합성 일별시세, 지수 적재, 재실행 결과 동일, 종가 `-` 행 건너뜀 |
| REQ-STAT-34, REQ-DATA-12, REQ-STAT-29, REQ-STAT-30, REQ-STAT-38 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/price/PriceBackfillJobIntegrationTest.java` | 정리매매 앞뒤 날 백필, 중단 뒤 재개 |
| REQ-STAT-27 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/DailyStatJobIntegrationTest.java` | 바꾸지 않고 합성 응답으로 그대로 통과 |
| REQ-DATA-09 | 수동 | 나중 | - | 합성 파일의 숫자 필드가 원본 녹화 값과 겹치지 않음 (원본과 필드별 대조 스크립트) |

## Deviation Log

- 영향 범위의 파일 수를 23개에서 26개로 바로잡았다(전체 29개 중 오류 응답 2개, 당일 빈 응답 1개만 그대로). 종목기본정보 2개는 상장주식수만 바꿨다
- 인적분할 재상장 행의 `FLUC_RT` -30.00은 사례(하한가) 자체라 원본과 같게 남았다. 그 밖의 숫자 필드는 원본 녹화 값과 겹치지 않음을 스크립트로 확인했다(같은 행 같은 필드, 다른 파일의 4자리 이상 숫자 모두)
- `DailyStatJobIntegrationTest`는 숫자를 바꾸지 않았고, 주석의 "녹화 응답"만 "KRX 테스트 응답"으로 고쳤다. 테스트 메서드와 `KrxStub.녹화()` 이름은 그대로 두었다
