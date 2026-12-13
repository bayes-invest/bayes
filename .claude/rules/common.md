---
description: 모든 Java 메인 코드에 적용되는 공통 규칙 (Lombok, 생성, 예외, 시간, 숫자, 설정과 상수, 주석, 포맷, 이름)
paths:
  - "**/src/main/java/**/*.java"
---

# Common

모듈 구성과 의존 방향은 `.claude/spec/requirements.md`의 ARCH 영역을 따른다.

## Lombok

- 허용: `@RequiredArgsConstructor`, `@Getter`, `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, `@Slf4j`, `@Builder(access = AccessLevel.PRIVATE)`
- 금지: `@Data`, `@Setter`, `@AllArgsConstructor`, `@Value`, 공개 `@Builder`
- DTO, 이벤트, 값 객체는 `record`로 쓴다

## 객체 생성

- 엔티티는 정적 팩토리로만 만든다. 생성자는 private + `@Builder(access = AccessLevel.PRIVATE)`, 필수 값 검증은 팩토리 안에서
- 팩토리 이름은 `create()`, `of()`, `from()`이 기본. 생성 의미가 다르면 의미를 드러내는 이름 (`Subscriber.join(chatId, clock)`)
- `record`는 생성자를 그대로 쓴다. 다른 객체에서 변환할 때만 `from()`, `of()` 팩토리를 둔다. 검증은 compact 생성자에

## 예외

- 공통 예외는 `BayesException(ErrorCode)`. `ErrorCode` 상수는 static import로 쓴다
  ```java
  throw new BayesException(DISCLOSURE_NOT_FOUND);
  ```
- `ErrorCode`는 코드와 메시지만 가진다. HTTP 상태는 웹의 `@ControllerAdvice`에서만 매핑한다
- 외부 API 오류는 client 계층이 `ExternalSourceException(source, retryable)`(`BayesException` 상속)로 바꿔 올린다
- 실패가 정상 흐름인 두 곳은 예외 대신 결과값을 돌려준다: **분류 파서**(`ParseResult.uncertain(reason)`), **요약 검증기**. 그 밖으로 넓히지 않는다

## 시간

- 인자 없는 `now()`를 부르지 않는다. `Clock` 빈을 주입받아 `LocalDateTime.now(clock)`
  (`LocalDate`, `LocalDateTime`, `ZonedDateTime`, `OffsetDateTime`, `Instant`, `System.currentTimeMillis()` 모두 해당. 골격 이후 ArchUnit이 막는다. 그 전에는 직접 지킨다)
- `Clock` 빈은 하나, 기준 시간대는 Asia/Seoul
- DB에는 `timestamptz`로 저장하고 애플리케이션에서 KST로 바꾼다

## 숫자

- 금액, 비율, 가격, 사용자에게 보이는 값은 `BigDecimal`. 비교는 `compareTo` (`equals`는 `1.0`과 `1.00`을 다르게 본다)
- 수익률, 초과수익률, 회귀 계수 같은 통계 연산은 `double`
- 사용자에게 보이는 숫자의 반올림과 표시 형식은 한곳(포맷터)에서만 처리한다. 반올림 규칙 자체는 추적표를 따른다

## 설정값과 상수

기준: **배포 없이 바꿔야 하는가**

- 그렇다 → `@ConfigurationProperties` record + `application.yml` (폴링 주기, 호출 한도, 타임아웃, 예산)
  ```java
  @ConfigurationProperties("dart.poll")
  public record DartPollProperties(Duration peakInterval, Duration offPeakInterval) {}
  ```
- 아니다, 바뀌면 코드와 테스트도 같이 바뀌어야 한다 → `private static final` 상수 (통계 정의, 판정 기준)
  ```java
  private static final int MIN_SAMPLE = 30;
  ```
- 명세에서 온 상수의 근거는 상수 옆 주석이 아니라 테스트의 `@Tag("REQ-…")`와 계획서가 가리킨다. 명세가 바뀌면 그 테스트에서 고칠 곳을 찾는다
- 매직넘버, 매직스트링 금지. 예외: `0`, `1`, 단위 환산(`60`, `1000`), 어노테이션 속성값
- 상수는 클래스 상단, 인스턴스 필드보다 위

## 주석

기준: **이름과 타입으로 표현할 수 없는 것만 주석으로 남긴다.** 설명 주석은 쓰지 않는다.

허용하는 예외:

- 통계 공식의 출처: `// 명세 §6.3 시장모형`
- 포트 인터페이스의 계약 한 줄 Javadoc: `/** 파싱 실패 시 예외 대신 uncertain을 반환한다. */`
- 나열을 구획하는 라벨 주석 (`ErrorCode`의 `// Collector`)
- `@Deprecated`와 짝을 이루는 Javadoc

배경과 이유는 주석이 아니라 추적표나 `docs/adr/`에 남긴다.

## 포맷

Spotless + Eclipse 포맷터가 자동으로 맞춘다 (파라미터 2개 이상이면 하나씩 줄바꿈, 닫는 괄호 단독 줄). 빌드의 `spotlessCheck`가 실패하면 `cd backend && ./gradlew spotlessApply`.

도구가 판단하지 못하는 세 가지만 지킨다:

- 주입 필드는 종류별로 묶고, 종류가 바뀌는 곳에만 빈 줄: 1) Query/CommandService 2) 포트(저장소, 외부 연동) 3) 그 밖의 컴포넌트 4) 프레임워크 객체와 설정 (`Clock`, `ApplicationEventPublisher`, `*Properties`)
- 메서드 본문에서 논리 단계가 바뀌면 빈 줄로 구분
- private 메서드는 그것을 처음 쓰는 메서드 바로 아래에, 호출되는 순서대로 둔다. 위에서 아래로 읽으면 실행 흐름이 따라가지도록 하기 위함이다
  - private 안에서 다시 부르는 private은 부르는 메서드 바로 아래에 둔다
  - 생성자에서 쓰는 private은 생성자 바로 아래에 둔다
  - 다음 public 메서드는 앞 public이 쓰는 private들이 끝난 뒤에 온다

## 이름

| 대상 | 규칙 | 예 |
|---|---|---|
| 서비스 | `{도메인}QueryService` / `{도메인}CommandService` | `DisclosureCommandService` |
| 이벤트 | 사실을 과거형으로 `{Fact}Event` | `DisclosureCollectedEvent` |
| 포트 | 역할 명사 | `DisclosureSource`, `MessageSender`, `TypeStatQuery` |
| 포트 구현 | 출처를 앞에 | `DartDisclosureSource`, `TelegramMessageSender` |
| 조회용 Map 변수 | `{키}To{값}` | `stockCodeToSubscribers` |
