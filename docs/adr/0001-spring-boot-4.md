# 0001. Spring Boot 4.x 채택

- 상태: 채택
- 날짜: 2026-10-02
- 관련: OQ-01, #4

## 맥락
명세 초안은 Spring Boot 3을 전제로 했다. 3.x의 무료 지원은 2026년 6월에 끝났다.
버전은 모든 모듈의 의존성(Spring AI, Resilience4j, Spring Batch, Jackson)과 패키지 경로를 정하므로, 골격 이후에 바꾸면 전 모듈을 고쳐야 한다.

## 결정
Spring Boot 4.x 최신 부 버전으로 시작한다. 기준 조합은 Spring Framework 7, Spring Batch 6, Spring AI 2.x, Jackson 3이다.
버전은 `gradle/libs.versions.toml` 한 곳에서 고정하고, 함께 쓰는 라이브러리의 호환 버전은 골격 전에 확인한다(명세 PRE-10).

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| 4.x 최신 부 버전 | 무료 지원 기간 안, Spring AI 2.x와 Resilience4j `spring-boot4` 아티팩트가 이 버전을 대상으로 함 | 자료와 예제가 3.x보다 적다, Jackson 3 패키지 변경 | 채택 |
| 3.5 유지 | 자료가 많고 익숙하다 | 무료 지원이 끝난 버전으로 새로 시작, 곧 다시 올려야 한다 | 기각 |

## 영향
- 버전 카탈로그: Resilience4j는 `resilience4j-spring-boot4`(2.4.0 이상), Spring AI는 2.x
- 골격 이슈 전에 ShedLock, QueryDSL(OpenFeign 포크), Testcontainers, WireMock, ArchUnit 호환 버전을 확인한다(PRE-10)
- 명세 §4.1
