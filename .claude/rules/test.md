---
description: 테스트 계층, 위치, 작성 규칙
paths:
  - "**/src/test/**"
  - "**/src/integrationTest/**"
  - "research/tests/**"
---

# Test

프론트엔드 테스트는 `frontend.md`를 따른다.

## 계층

| 계층 | 대상 | 방식 | 위치 |
|---|---|---|---|
| 단위 | 계산, 판정, 파서, 검증기, 렌더러, 엔티티 상태 전이 | 순수 JUnit, Spring 컨텍스트 없음 | `src/test` |
| 골든 | 실제 공시 → 기대 유형과 숫자 | 저장한 실제 응답 + 파라미터 테스트 | `src/test` |
| 계약 | 외부 API 응답 해석, 오류 코드 | WireMock + 녹화 응답 | `src/test` |
| 아키텍처 | 모듈 의존, 인자 없는 `now()` 금지 | ArchUnit | `src/test` |
| 저장소 | JPA, QueryDSL, JDBC SQL, 마이그레이션 | Testcontainers PostgreSQL | `src/integrationTest` |
| 통합 | 모듈을 잇는 이벤트 흐름, 중복, 재시작 | Spring Boot Test + Testcontainers + WireMock | `src/integrationTest` |
| 배치 | 잡 재시작, 재실행 결과 동일성 | spring-batch-test + Testcontainers | `src/integrationTest` |
| 교차검증 | 통계 결과 Java ↔ Python | pytest | `research/tests` (빌드 밖) |

- `backend/`에서 `./gradlew test`: 도커 없이 빠르게. `./gradlew integrationTest`: 도커 필요
- H2를 쓰지 않는다. `ON CONFLICT`, `percentile_cont`, 파티션 테이블이 다르게 동작해 운영에서만 깨진다
- 시각은 고정 `Clock`을 주입한다

## 순서와 추적

- 기대값이 명세에 있는 순수 로직은 테스트를 **먼저** 쓴다. 계획서 검증 표의 "순서" 칸을 따른다
- 먼저 쓴 테스트는 대상 공개 API의 뼈대(시그니처 + `throw new UnsupportedOperationException()`)와 함께 쓴다.
  컴파일되고, **기대한 이유로 실패하는지**(빨간불) 한 번 돌려 확인한 뒤 사용자에게 보인다
- 사용자가 확인한 먼저 테스트는 구현 중 고치지 않는다. 틀렸다고 보면 근거를 들어 사용자 승인을 받는다
- 테스트 클래스나 메서드에 `@Tag("REQ-{ID}")`를 붙인다. 여러 REQ를 검증하면 태그를 여러 개

## 작성

- 파일명은 `src/test`의 테스트(단위, 골든, 계약, 아키텍처)가 `{Class}Test`, `src/integrationTest`의 테스트가 `{Class}IntegrationTest`. 대상 클래스가 하나가 아니면 검증하는 대상을 이름으로 (`ArchitectureTest`, `DisclosureAlertFlowIntegrationTest`)
- 테스트 패키지는 `src/main/java`의 패키지 구조를 미러링한다. 대응 패키지가 없으면 루트 `bayes`에 둔다
- 메서드명은 한글 서술형, `@Nested` + `@DisplayName`으로 묶는다
- 본문은 `// given` / `// when` / `// then`. 준비가 없으면 `// given` 생략, 실행과 검증이 한 문장이면 `// when & then`
- 검증은 AssertJ. 여러 값을 함께 볼 때는 `assertSoftly`
- 예외는 타입과 `errorCode`까지 검증한다. 결과값을 돌려주는 파서와 검증기는 `uncertain` 결과를 검증한다
  ```java
  assertThatThrownBy(() -> service.find(rceptNo))
          .isInstanceOf(BayesException.class)
          .extracting(e -> ((BayesException) e).getErrorCode())
          .isEqualTo(DISCLOSURE_NOT_FOUND);
  ```
- **명세 임계값은 바로 위와 아래를 모두 테스트한다** (15:29와 15:30, 표본 29와 30). 한쪽만 보면 `<`와 `<=` 실수가 통과한다
- `double` 비교는 허용 오차로: `isCloseTo(expected, within(1e-9))`
- 목(mock)은 외부 연동 대체와 실패 주입에만. LLM은 가짜 구현을 쓰고, 실제 LLM 호출 테스트는 기본 빌드에서 뺀다
- 배치 테스트는 같은 잡을 두 번 돌려 결과 행 수와 값이 같은지 검증한다
- Fixture는 테스트 패키지의 `fixture/`에, 메서드명은 한글 시나리오 (`DisclosureFixture.제3자배정_유상증자()`)
  - 단위 테스트용은 저장하지 않은 엔티티나 DTO를 돌려주는 static 팩토리 클래스 `{Domain}Fixture`
  - `src/integrationTest`용은 `{Domain}FixtureSaver`(`@TestComponent`). 엔티티는 `{Domain}Fixture`로 만들고 저장만 맡는다
  - `@TestComponent`는 컴포넌트 스캔에서 빠지므로 테스트 클래스에 `@Import({Domain}FixtureSaver.class)`로 등록하고 `@Autowired`로 받는다. integrationTest는 `src/test` 출력을 클래스패스에 가진다 (`build.gradle`)
