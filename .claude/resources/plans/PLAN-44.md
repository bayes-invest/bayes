# [PLAN-44] KRX Open API 가격 client와 인증키 마스킹

> 이슈: #44 / 브랜치: feat/44-krx-client
> 요구사항: REQ-DATA-11, REQ-BASE-53, REQ-STAT-38, REQ-STAT-26 / 근거: REQ-PRE-06, REQ-DATA-07, ADR-0008, #41 녹화 응답

## 목표
가격 적재(종목 마스터, dailyPriceJob, 5년 백필)가 쓸 KRX Open API client를 도메인 포트 뒤에 만든다. 인증키 마스킹과 호출 한도를 KIS 전제에서 KRX 기준으로 바꾼다.
적재 배치, `daily_price` 마이그레이션, 수익률 계산(STAT-37, 39)은 이 이슈 범위 밖이다.

## 영향 범위
- 신규: `src/main/java/bayes/domain/market/` - 시장 구분, 일별 시세, 지수, 상장 종목 값 타입과 포트 `MarketDataSource`, `CallQuota`
- 신규: `src/main/java/bayes/client/krx/` - 설정, `RestClient`, 포트 구현, 응답 DTO
- 신규: `src/main/java/bayes/persistence/RedisCallQuota.java` - 하루 호출 수 카운터
- 수정: `src/main/java/bayes/common/http/SecretMasking.java` - KRX `AUTH_KEY`(헤더, 쿼리) 추가, KIS 헤더(`appkey`, `appsecret`) 제거
- 수정: `src/main/java/bayes/common/error/ExternalSource.java` - `KRX` 추가, `KIS` 제거
- 삭제: `src/main/java/bayes/client/kis/` (package-info뿐이다. KIS는 research 전용, REQ-DATA-13)
- 수정: `src/main/resources/application.yml` - `client.krx`
- 수정: `.claude/rules/client.md`(외부 연동 목록, 마스킹 목록), `.claude/rules/module.md`(외부 호출 목록의 KIS), `.claude/rules/stats.md`("가격은 수정주가만 쓴다"를 ADR-0008, REQ-STAT-37에 맞게)
- 수정: `research/krx/krx_probe.py` - `watch` 명령 (D4)
- 수정: `.claude/spec/requirements.md` - BASE-53, STAT-26, STAT-38, DATA-11 상태와 측정 결과

## 구현 계획
> 의존 방향 순서로.

1. **common**: `ExternalSource`에 `KRX`를 추가하고 `KIS`를 뺀다 (REQ-DATA-11, REQ-DATA-13). `SecretMasking`이 쿼리 `AUTH_KEY=`(대소문자 무시)와 헤더 `AUTH_KEY`를 가린다. 기존 공개 API(`maskUri`, `maskHeaders`)는 그대로 둔다 (REQ-BASE-53)
2. **domain**: `bayes.domain.market` (REQ-DATA-11)
   - `Market` (KOSPI, KOSDAQ). KRX `MKT_NM`과 같은 이름이다
   - `DailyQuote`(stockCode, name, market, tradeDate, close, change, volume). 가격은 `BigDecimal`이다 (REQ-BASE-54)
   - `IndexQuote`(market, tradeDate, close)
   - `ListedStock`(stockCode, name, market, listedDate, listedShares)
   - `FetchResult<T>`(rows, skippedCodes): 형식 오류로 건너뛴 행의 종목코드를 함께 돌려준다 (D3)
   - 포트 `MarketDataSource`: `fetchDailyQuotes(LocalDate, Market)`, `fetchIndex(LocalDate, Market)`(그날 행이 없으면 `Optional.empty()`), `fetchListedStocks(LocalDate, Market)`. 비거래일과 미제공일은 빈 결과이고, 실패는 `ExternalSourceException`이다
   - 포트 `CallQuota`: `boolean tryAcquire(ExternalSource source, LocalDate day, int dailyLimit)` (D1, D2)
3. **persistence**: `RedisCallQuota`. KST 날짜 키(`quota:{source}:{yyyyMMdd}`)를 INCR하고 2일 TTL을 건다. Redis 장애면 경고 로그를 남기고 허용한다(D5) (REQ-STAT-38)
4. **client/krx** (REQ-DATA-11, REQ-STAT-38, REQ-BASE-53)
   - `KrxProperties`: baseUrl(https만, 로컬호스트는 http 허용), apiKey(`toString` 마스킹), 연결과 읽기 타임아웃, retry, rate-limit(초당 호출 수), daily-limit(기본 9,000, D1)
   - `KrxClientConfiguration`: `RestClient`(`MaskingLoggingInterceptor`), Retry, RateLimiter 빈
   - `KrxMarketDataSource implements MarketDataSource`
     - API 경로: 유가 `/svc/apis/sto/stk_bydd_trd`, `/svc/apis/sto/stk_isu_base_info`, `/svc/apis/idx/kospi_dd_trd`, 코스닥 `ksq_*`, `kosdaq_dd_trd`. 요청은 `basDd`, 헤더 `AUTH_KEY`
     - 지수는 `IDX_NM`이 정확히 "코스피", "코스닥"인 행만 쓴다 (REQ-DATA-07)
     - 호출 전에 `CallQuota`를 확인한다. 상한을 넘으면 호출하지 않고 `EXTERNAL_RATE_LIMITED`(재시도 안 함)를 던진다
     - 오류 해석: HTTP 401은 `EXTERNAL_AUTH_FAILED`(재시도 안 함, 외부 상태 `401`. 본문 `respMsg`는 담지 않는다), 429는 `EXTERNAL_RATE_LIMITED`, 5xx와 연결 실패는 `EXTERNAL_UNAVAILABLE`(재시도), 본문 해석 실패는 `EXTERNAL_BAD_RESPONSE`
     - 행 해석: 숫자 문자열(쉼표 없음, 부호 포함)을 `BigDecimal`과 `long`으로 바꾼다. 필수 값이 비었거나 형식이 다르면 그 행만 건너뛴다(D3). `MKT_NM`이 요청 시장과 다른 행도 건너뛴다
   - `dto/KrxResponse`: `OutBlock_1` 배열과 행 DTO(문자열 필드). 필드명은 REQ-PRE-06 목록만 쓴다
5. **설정과 문서**: `application.yml`에 `client.krx`를 두고 키는 `${KRX_API_KEY:}`로 받는다. `client/kis`를 삭제하고 rules 세 파일을 고친다
6. **research**: `krx_probe.py watch {api} {basDd} {종료 HH:MM} {간격 분}`. 응답 행 수가 0에서 바뀌는 첫 시각을 기록한다 (REQ-STAT-26, D4). 평일 하루 측정한 결과를 STAT-26에 적는다

## 결정 필요
- [x] D1. 하루 호출 상한 - **9,000건 기본값(설정값)**. research와 같은 키를 써서 약 1,000건 여유를 둔다 (2026-11-24 사용자 결정, REQ-STAT-38). 대안: 10,000, research 키 분리
- [x] D2. 카운터 저장 위치 - **Redis**(KST 날짜 키, TTL). 재시작과 프로세스 간 공유 때문이다 (2026-11-24 사용자 결정). 대안: 메모리
- [x] D3. 형식 오류 행 - **그 행만 건너뛰고 종목코드를 결과에 담는다**. 알림은 적재 배치가 정한다 (2026-11-24 사용자 결정). 대안: 응답 전체 실패
- [x] D4. 당일분 제공 시각 측정 - **research `watch` 명령**. 평일 하루 00:00~10:00, 10분 간격 (2026-11-24 사용자 결정). 대안: 적재 배치 이슈로 미룸
- [x] D5. Redis 장애 때 카운터 - **허용하고 경고 로그를 남긴다** (계획 작성자 판단. `RedisAlertThrottle`과 같은 방향). 평일 호출은 하루 4건이고 백필 전체도 약 5,200건이라, 장애 중에 상한을 넘을 위험이 막힌 적재보다 작다. 사용자가 원하면 차단으로 바꾼다

## 검증

> 먼저 테스트 확인: 완료 (2026-11-24)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-BASE-53 | 단위 | 먼저 | `src/test/java/bayes/common/http/SecretMaskingTest.java` | 쿼리 `AUTH_KEY=값`(대소문자 섞임, 다른 파라미터 앞뒤)을 가린다. 헤더 `AUTH_KEY`, `auth_key`를 가린다. 원본 헤더는 바뀌지 않는다. `AUTH_KEYS=`처럼 이름이 다른 파라미터는 그대로 둔다. 기존 DART, 텔레그램 시나리오는 유지하고 KIS 헤더 시나리오는 지운다 |
| REQ-DATA-11 | 계약 | 나중 | `src/test/java/bayes/client/krx/KrxMarketDataSourceContractTest.java` | 녹화 응답 재생. 정상(필드 해석, `BigDecimal` 종가, 부호 있는 전일대비), 분할일, 거래정지 행(거래량 0), 상장 첫날, 폐지 다음 날(그 종목 없음), 당일과 비거래일 빈 응답 → 빈 결과, 지수 "코스피"만 고르고 "(외국주포함)" 제외, 종목기본정보 `ISU_SRT_CD`를 종목코드로 |
| REQ-DATA-11 | 계약 | 나중 | 같은 파일 | 오류: 401 두 종류 → `EXTERNAL_AUTH_FAILED`, 재시도 안 함, 외부 상태에 `respMsg` 없음. 5xx → 재시도 후 `EXTERNAL_UNAVAILABLE`. 깨진 JSON → `EXTERNAL_BAD_RESPONSE`. 요청 헤더에 `AUTH_KEY`가 실리고 쿼리에는 키가 없다 |
| REQ-DATA-11 | 계약 | 나중 | 같은 파일 | 형식 오류 행(종가 빈 문자열, 문자 섞인 거래량)과 다른 `MKT_NM` 행은 건너뛰고 `skippedCodes`에 담긴다. 나머지 행은 돌려준다 |
| REQ-STAT-38 | 계약 | 나중 | 같은 파일 | 가짜 `CallQuota`로 상한 직전(8,999번째)은 호출하고, 상한(9,000번째 다음)은 호출하지 않고 `EXTERNAL_RATE_LIMITED`. WireMock 요청 수로 확인 |
| REQ-STAT-38 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/RedisCallQuotaIntegrationTest.java` | 상한까지 true, 상한 다음 false. 날짜가 바뀌면 다시 센다. 키에 TTL이 있다. Redis가 멈추면 true |
| REQ-BASE-53 | 단위 | 나중 | `src/test/java/bayes/client/krx/KrxPropertiesTest.java` | `toString`에 키가 없다. http 원격 baseUrl은 거부, 로컬호스트 http는 허용. daily-limit 0 이하는 거부 |
| REQ-DATA-11 | 아키텍처 | 나중 | `src/test/java/bayes/architecture/ArchitectureTest.java` | 기존 규칙으로 domain.market이 client와 Spring Web을 모른다(추가 규칙 없이 통과 확인) |
| REQ-STAT-26 | 수동 | - | 추적표 STAT-26 행 | `watch` 측정 결과(날짜, 처음 행이 생긴 시각)와 정한 적재 시각 |

## Deviation Log
- 2026-11-24: 먼저 테스트는 기존 공개 API(`SecretMasking.maskUri`, `maskHeaders`)를 불러 뼈대가 필요 없었다. KIS 헤더(`appkey`, `appsecret`) 케이스와 `tr_id` 예시는 KRX 기준으로 바꿨다
- `src/test/java/bayes/client/krx/fixture/KrxFixtures.java`: ArchUnit 위반 테스트가 "다른 client" 예로 쓰던 `KisFixtures`를 옮기고 이름을 바꿨다(`DartFixtures.UsesKis` → `UsesKrx`) - 이유: `client/kis` 삭제. 규칙과 기대값은 그대로다
- `KrxClientConfiguration`: 앱(`BatchApplication`)의 `@Import`에 넣지 않았다 - 이유: 쓰는 쪽(적재 배치)이 아직 없다. 지금 넣으면 batch 기동에 `KRX_API_KEY`가 필수가 된다. 연결은 적재 배치 이슈에서 한다
- `build.gradle`, `libs.versions.toml`: `resilience4j-ratelimiter` 추가 (기존 resilience4j 버전) - 이유: 계획의 RateLimiter
- `KrxMarketDataSource`: 하루 호출 수와 RateLimiter를 재시도의 시도마다 건다 - 이유: 재시도도 실제 호출이라 키 한도를 쓴다. 403도 `EXTERNAL_AUTH_FAILED`로 본다(녹화 없음)
- `.github/ISSUE_TEMPLATE/*.md`: 관련 모듈 체크 항목의 "KIS"를 "KRX"로 바꿨다 - 이유: 같은 KIS 전제 정리
- 확인: 셸에 `DART_API_KEY`가 있으면 `ServerConfigurationBindingTest.인증키_환경변수가_없으면_기동이_실패한다`가 실패한다(기존 테스트, 이번 변경과 무관). 키 환경변수를 빼고 전체 `./gradlew test`가 통과했다
