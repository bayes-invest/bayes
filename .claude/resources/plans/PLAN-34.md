# [PLAN-34] 관리자 알림 텔레그램 발송

> 이슈: #34 / 브랜치: feat/34-admin-alert-telegram
> 요구사항: REQ-BASE-17, REQ-BASE-18, REQ-BASE-19, REQ-BASE-37, REQ-BASE-38, REQ-BASE-53, REQ-COL-20, REQ-COL-21, (부분) REQ-OPS-10

## 목표
#25의 임시 `LoggingAdminAlert`(ERROR 로그만 남김)를 텔레그램 관리자 봇 발송으로 바꾼다. 같은 제목은 10분에 한 번만 보내고, 실패해도 호출한 쪽을 막지 않으며, 봇 토큰이 로그나 예외 메시지에 남지 않게 한다.

## 영향 범위
- 신규: `domain/notify/port/AlertThrottle.java` - 같은 제목 알림의 중복을 막는 포트
- 신규: `persistence/RedisAlertThrottle.java` - Redis `SET NX EX` 구현
- 신규: `client/telegram/{TelegramClientConfiguration, TelegramAdminProperties, TelegramAdminAlert, TelegramAdminSender, TelegramErrorTranslator}.java`, `client/telegram/dto/{SendMessageRequest, TelegramResponse}.java`
- 신규: `common/http/{SecretMasking, MaskingLoggingInterceptor}.java` - 인증 값 마스킹과 요청 로그 (D1)
- 수정: `client/dart/DartClientConfiguration.java` - `RestClient`에 마스킹 인터셉터를 단다
- 수정: `app/server/ServerApplication.java` - `@Import`에 `TelegramClientConfiguration` 추가
- 수정: `app/server/config/LoggingAdminAlert.java` - `provider=logging`일 때만 등록한다 (D4)
- 수정: `application.yml`, `application-local.yml`, `.env.example` - `client.telegram.admin.*`, `TELEGRAM_ADMIN_BOT_TOKEN`, `TELEGRAM_ADMIN_CHAT_ID`
- 수정: `requirements.md` - 상태 갱신

## 구현 계획

1. **domain**: `AlertThrottle` 포트 (REQ-BASE-38)
   - `boolean tryAcquire(String title, Duration window)`: 창 안에 같은 제목이 없으면 자리를 잡고 true를 돌려준다
   - `void holdFor(String title, Duration duration)`: 발송에 실패하면 자리의 남은 시간을 실패 대기 시간(기본 1분)으로 줄인다 (리뷰 L1)
2. **persistence**: `RedisAlertThrottle`. 키는 `alert:dedup:{제목 SHA-256 앞 16자리}`, `SET NX EX {window}`. Redis가 장애면 WARN을 남기고 true를 돌려줘 그냥 보낸다 (D3) (REQ-BASE-38)
3. **common.http**: 마스킹 (D1) (REQ-BASE-53)
   - `SecretMasking.maskUri(URI)`: 쿼리 `crtfc_key`, 경로 `/bot{토큰}/`을 `****`로 바꾼다
   - `SecretMasking.maskHeaders(HttpHeaders)`: `appkey`, `appsecret`, `authorization`의 값을 가린다(대소문자 무시)
   - `MaskingLoggingInterceptor`(`ClientHttpRequestInterceptor`): 메서드, 가린 URI, 상태, 걸린 시간을 DEBUG로 남긴다. 본문은 남기지 않는다. DART와 텔레그램 `RestClient`에 단다. KIS는 client가 생길 때 단다
4. **client.telegram**
   - `TelegramAdminProperties`(`client.telegram.admin`): base-url(https만, 로컬호스트는 http 허용), bot-token(형식 `숫자:영숫자_-`, 실패 리포트에 값이 찍히지 않게 `@AssertTrue`), chat-id(`-?숫자`), connect/read timeout, retry, dedup-window(기본 10m). `toString`에서 토큰을 가리고 chat-id는 뒤 4자리만 남긴다(REQ-OPS-15). 서비스 봇과 다른 설정 이름과 환경변수를 쓴다 (REQ-OPS-10 중 토큰 분리)
   - `TelegramErrorTranslator`: 텔레그램 오류 응답을 `ExternalSourceException(TELEGRAM)`으로 바꾼다. 서비스 봇 발송기도 같은 해석을 쓴다
     - `ExternalSourceException translate(int httpStatus, TelegramResponse body)`
     - 429 → EXTERNAL_RATE_LIMITED, retryable true, retryAfter = `parameters.retry_after`초. 값이 없으면 retryAfter 없음 (REQ-BASE-17)
     - 403 → RECIPIENT_BLOCKED, retryable false (REQ-BASE-18)
     - 400 → EXTERNAL_BAD_RESPONSE, retryable false (REQ-BASE-19)
     - 401, 404(토큰 오류) → EXTERNAL_AUTH_FAILED, retryable false. 5xx → EXTERNAL_UNAVAILABLE, retryable true (REQ-BASE-15). 본문이 없거나 해석할 수 없으면 HTTP 상태만으로 판단한다
     - 2xx인데 `ok=false` → EXTERNAL_BAD_RESPONSE, retryable false
     - 예외의 외부 상태에는 HTTP 상태만 담는다. `description`은 토큰을 담지 않지만 길이가 일정하지 않아 담지 않는다
   - `TelegramAdminSender`: `POST /bot{token}/sendMessage`(`chat_id`, `text`, parse_mode 없음). 오류 응답은 `TelegramErrorTranslator`로 바꾸고, 타임아웃과 연결 실패는 EXTERNAL_UNAVAILABLE, retryable true. Spring 예외 메시지에는 토큰이 든 URL이 담기므로 원인 예외를 잇지 않는다. 동기 발송, 연결 2초, 읽기 3초, 재시도는 전송 실패(외부 상태 없는 retryable)에만 1회 2초 후(설정값). 429는 관리자 알림에서 기다리지 않고 WARN으로 끝낸다 (D2)
   - `TelegramAdminAlert implements AdminAlert` (REQ-BASE-37, 38)
     - `tryAcquire(title, window)`가 false면 보내지 않고 DEBUG만 남긴다
     - 본문은 `[{level}] {title}` 줄과 `detail` 줄. 텔레그램 한도 4096자를 넘으면 잘라낸다. detail이 null이면 제목 줄만
     - 발송이 실패하면 `release(title)` 후 WARN(예외 클래스, ErrorCode, 외부 상태만) 남기고 반환한다. 예외를 올리지 않는다
   - `TelegramClientConfiguration`: properties 바인딩, `RestClient` 생성(빈으로 노출하지 않음, REQ-BASE-06), `bayes.admin-alert.provider=telegram`(기본값)일 때 `AdminAlert` 빈 등록. properties 바인딩과 검증도 이 조건 안에서 해 logging이면 토큰이 필요 없다 (D4)
5. **app.server**: `@Import(TelegramClientConfiguration)`. `LoggingAdminAlert`는 `provider=logging`일 때만 등록한다. `application-local.yml`과 통합 테스트 설정은 logging (D4)
6. **문서**: `.env.example`에 키 이름 추가, `requirements.md` 상태 갱신. REQ-COL-20, 21은 기존 단위 테스트에 더해 실제 발송 구현이 생기므로 DONE. REQ-OPS-10의 Grafana 알림 규칙 연결은 관측 스택(OQ-20)을 정한 뒤라 TODO로 둔다

범위 밖: 서비스 봇 발송, 429의 `retry_after` 대기와 403 차단 시 구독 해지 같은 반응(발송기 이슈). 이번에는 오류 해석까지만 한다 (D5).

## 결정 필요
- [x] D1. 공유 마스킹 인터셉터 위치 → `bayes.common.http`. `bayes.client` 바로 아래에는 클래스를 둘 수 없고(REQ-ARCH-09), `bayes.client.*` 하위 패키지는 client끼리 참조 금지(REQ-ARCH-06)에 걸린다. common이 spring-web을 알게 되지만 ArchUnit 규칙은 바꾸지 않는다
- [x] D2. 동기 발송, 짧은 타임아웃(연결 2초, 읽기 3초), 전송 실패에만 재시도 1회(2초 후). 최악일 때 수집 회차가 약 12초 멈춘다. 비동기는 배치처럼 바로 끝나는 프로세스에서 알림을 잃을 수 있어 고르지 않았다
- [x] D3. 중복 제거용 Redis가 장애면 WARN을 남기고 그냥 보낸다. 반복은 폴링 주기(60초)에 묶인다. 단 건너뛴 행마다 알리는 경로(`CollectRoundService.skip`)는 회차 안에서 행 수만큼 반복될 수 있다(리뷰 L1, 남은 위험)
- [x] D4. `bayes.admin-alert.provider=telegram|logging`(기본 telegram). local 프로필과 통합 테스트는 logging (REQ-BASE-03 허용 범위)
- [x] D5. 텔레그램 오류 매핑(REQ-BASE-17, 18, 19)을 이번에 함께 한다. 서비스 봇 발송기가 같은 `TelegramErrorTranslator`를 쓴다

## 검증

> 먼저 테스트 확인: 완료 (2026-11-24)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-BASE-37 | 단위 | 먼저 | `src/test/java/bayes/client/telegram/TelegramAdminAlertTest.java` | 발송자가 `ExternalSourceException`, `RuntimeException`을 던져도 `send`가 예외 없이 반환하고 WARN이 남는다. 실패하면 `release(title)`가 불린다 |
| REQ-BASE-38 | 단위 | 먼저 | `src/test/java/bayes/client/telegram/TelegramAdminAlertTest.java` | `tryAcquire`가 false면 발송하지 않는다. true면 한 번 보낸다. `tryAcquire`에 설정한 창(10분)이 넘어간다. 성공하면 `release`를 부르지 않는다 |
| REQ-BASE-37 | 단위 | 먼저 | `src/test/java/bayes/client/telegram/TelegramAdminAlertTest.java` | 본문은 `[ERROR] 제목` 줄과 detail 줄. detail이 null이면 제목 줄만. 4096자는 그대로 두고 4097자는 4096자로 자른다 |
| REQ-BASE-17 | 단위 | 먼저 | `src/test/java/bayes/client/telegram/TelegramErrorTranslatorTest.java` | 429 + `retry_after: 5` → RATE_LIMITED, retryable, retryAfter 5초. 429에 `retry_after`가 없으면 retryAfter 없음 |
| REQ-BASE-18 | 단위 | 먼저 | `src/test/java/bayes/client/telegram/TelegramErrorTranslatorTest.java` | 403 → RECIPIENT_BLOCKED, retryable false |
| REQ-BASE-19 | 단위 | 먼저 | `src/test/java/bayes/client/telegram/TelegramErrorTranslatorTest.java` | 400 → EXTERNAL_BAD_RESPONSE, retryable false. 401, 404 → AUTH_FAILED. 500, 502 → UNAVAILABLE, retryable. 499(4xx 기타) → BAD_RESPONSE. 본문 null도 같은 결과. 200 + `ok=false` → BAD_RESPONSE |
| REQ-BASE-53 | 단위 | 먼저 | `src/test/java/bayes/common/http/SecretMaskingTest.java` | `crtfc_key` 값이 가려지고 다른 쿼리는 그대로. 쿼리 맨 앞, 중간, 끝 위치. `/bot123:abc/sendMessage`의 토큰이 가려진다. `/bot`이 아닌 경로는 그대로. `appkey`, `appsecret`, `Authorization`(대소문자 섞어서)이 가려지고 다른 헤더는 그대로 |
| REQ-BASE-53 | 단위 | 나중 | `src/test/java/bayes/common/http/MaskingLoggingInterceptorTest.java` | 인터셉터가 남긴 로그에 토큰과 인증키가 없다. 요청 본문은 로그에 없다 |
| REQ-BASE-38 | 통합 | 나중 | `src/integrationTest/java/bayes/persistence/RedisAlertThrottleIntegrationTest.java` | 같은 제목의 두 번째 `tryAcquire`는 false, 다른 제목은 true. 창(테스트는 1초)이 지나기 전 false, 지나면 다시 true. `release` 후 true. Redis가 멈추면 true |
| REQ-BASE-37 | 계약 | 나중 | `src/test/java/bayes/client/telegram/TelegramAdminSenderContractTest.java` | 녹화한 실제 응답(토큰과 chat_id 지움): `sendMessage` 성공, 400(없는 chat_id). 요청 경로와 본문(`chat_id`, `text`). 429, 403, 5xx, 타임아웃이 번역기 결과대로 나오고 예외 메시지에 토큰이 없다. 전송 실패는 2회 호출, 429와 4xx는 1회 호출 |
| REQ-BASE-36 | 단위 | 나중 | `src/test/java/bayes/client/telegram/TelegramAdminPropertiesTest.java` | 토큰, chat-id 형식 위반, http base-url은 검증 실패. `toString`에 토큰이 없고 chat-id는 뒤 4자리만 |
| REQ-BASE-36 | 통합 | 나중 | `src/test/java/bayes/client/telegram/TelegramAdminPropertiesStartupTest.java` | provider=telegram이고 토큰이 없으면 기동 실패, 실패 리포트에 토큰 값이 없다. provider=logging이면 토큰 없이 뜬다 (D4) |
| REQ-BASE-05 | 통합 | 나중 | `src/test/java/bayes/app/server/config/ServerConfigurationBindingTest.java` | provider별로 `AdminAlert` 빈이 `TelegramAdminAlert` 또는 `LoggingAdminAlert` 하나뿐이다 |

녹화: 성공과 400 응답은 관리자 봇이 있어야 녹화할 수 있다(REQ-PRE-07, 사용자). 429, 403은 일부러 만들기 어려워 공식 문서(Bot API `ResponseParameters`)의 형식으로 쓰고 출처를 주석에 적는다. 봇을 만들기 전에는 성공과 400도 문서 형식으로 쓰고, 녹화본이 생기면 바꾼다.

## Deviation Log
- 뼈대: `src/main/java/bayes/domain/notify/port/AlertThrottle.java`(포트, 완성), `src/main/java/bayes/client/telegram/dto/TelegramResponse.java`(DTO, 완성), `src/main/java/bayes/client/telegram/TelegramErrorTranslator.java`, `src/main/java/bayes/client/telegram/TelegramAdminSender.java`, `src/main/java/bayes/client/telegram/TelegramAdminAlert.java`, `src/main/java/bayes/common/http/SecretMasking.java`
- 먼저 테스트가 정한 공개 API: `TelegramAdminAlert(TelegramAdminSender, AlertThrottle, Duration dedupWindow)`, `TelegramAdminSender.send(String text)`(테스트는 Mockito로 실패를 주입한다), `TelegramErrorTranslator.translate(int, TelegramResponse)`(static), `SecretMasking.maskUri(URI): String`, `SecretMasking.maskHeaders(HttpHeaders): HttpHeaders`(원본은 바꾸지 않는다). 가린 값은 `****`
- 번역기의 "4xx 기타" 케이스는 계획의 499 대신 실제 Bot API가 돌려주는 409(Conflict)로 썼다. 기대값은 같다(EXTERNAL_BAD_RESPONSE, retryable false)
- `src/main/java/bayes/client/telegram/TelegramAdminProperties.java`: 재시도 설정을 `Retry(maxAttempts, interval)`(고정 간격)로 두었다 - 이유: D2는 1회 재시도라 지수 백오프의 배수가 의미 없다
- `src/main/java/bayes/client/telegram/TelegramAdminAlert.java`: `tryAcquire`, `release`에서 나는 예외까지 잡아 WARN으로 끝낸다 - 이유: 포트 계약(실패를 올리지 않는다)이 throttle 구현에 기대지 않게
- `src/main/java/bayes/client/telegram/TelegramAdminAlert.java`: 4096자로 자를 때 서로게이트 쌍이 갈리면 4095자에서 자른다 - 이유: 깨진 문자를 보내지 않게. 먼저 테스트(ASCII) 결과는 같다
- `src/main/java/bayes/client/telegram/TelegramAdminSender.java`: 토큰을 URI 변수 대신 경로 문자열에 넣는다 - 이유: 변수로 넘기면 `:`가 `%3A`로 인코딩되어 문서 형식(`/bot<token>/METHOD`)과 달라진다(계약 테스트에서 발견, 사용자 승인 2026-11-24)
- `src/main/java/bayes/client/telegram/TelegramClientConfiguration.java`: 재시도 대상을 "retryable이고 429가 아님"으로 바꿨다. 5xx도 재시도한다 - 이유: 계획 4번의 "전송 실패에만"이 REQ-BASE-21(타임아웃, 5xx, 연결 실패 재시도)과 어긋났다. REQ를 따른다(사용자 승인 2026-11-24)
- 확인 필요: 개발자 셸에 `SPRING_PROFILES_ACTIVE=local`이 있으면 `./gradlew test`가 local 프로필(provider=logging)로 돈다. 프로필 없이 돌리면 `ServerConfigurationBindingTest` 3건이 실패한다(기본 telegram인데 `LoggingAdminAlert`만 import). 계획의 나중 행(provider별 조립)에서 provider를 테스트에 명시해 고친다
- 해결: 위 "확인 필요"는 `ServerConfigurationBindingTest`에서 프로필을 비우고(`spring.profiles.active=`) provider별 조립 테스트를 더해 해결했다
- 리뷰 L1 (사용자 결정 2026-11-24, 선택지 a): 텔레그램 장애 중 발송이 실패하면 `release`로 자리를 풀어, 같은 페이지의 다음 행 알림이 다시 약 12초 발송을 시도했다. 회차 시간 상한은 페이지 사이에서만 재므로 한 페이지에 수십 분이 걸려 `lockAtMostFor`를 넘을 수 있었다. `AlertThrottle.release`를 `holdFor(title, duration)`로 바꾸고, 실패하면 자리를 `failure-cooldown`(기본 1분, 설정값)으로 줄인다. 장애 중에는 1분에 한 번만 시도하고 복구 뒤 1분 안에 다시 보낸다. 확인받은 먼저 테스트 `자리를_풀어_다음_호출에서_다시_보낼_수_있게_한다`를 이 결정에 맞춰 `자리를_실패_대기_시간으로_줄여_...`로 바꿨다
- 리뷰 L1 남은 위험: Redis 장애 중에는 `skip` 경로 알림이 회차당 행 수만큼 나갈 수 있다. 건너뛴 행을 회차 끝에 한 건으로 모으는 방안(선택지 c)은 이번 범위에 넣지 않았다
- 리뷰 L2: `TelegramAdminAlert`에서 발송 실패 WARN을 먼저 남기고 `holdFor` 실패는 따로 WARN으로 남긴다. `tryAcquire`가 어떤 예외를 던져도 D3대로 그냥 보낸다
- 보안 리뷰 M1, L1: `SecretMasking`의 봇 토큰 정규식을 호스트 위치에 의존하지 않게 바꿨다(게이트웨이 경로 접두, `%3A` 인코딩). `crtfc_key`는 대소문자를 무시한다
- 보안 리뷰 L2(DART `status` 문자열 검증)는 DART client 쪽 일이라 별도 이슈로 넘긴다. L3(`maskHeaders` 호출 지점)은 KIS client 이슈에서 확인한다
- 녹화 (2026-11-24): 관리자 봇을 만든 뒤 성공과 400 응답을 실제로 녹화해 합성본(`synthetic-ok.json`, `synthetic-400.json`)을 바꿨다. 403, 429는 합성본을 유지한다
