# 0006. 모듈 구성 확장: messaging 계층, Redis 위치, 아키텍처 테스트 모듈

- 상태: 일부 대체됨(→ 0007): 모듈 디렉터리, architecture-test 모듈
- 날짜: 2026-11-05
- 관련: ADR-0002, ADR-0005, REQ-ARCH-03, REQ-ARCH-05, REQ-ARCH-07, REQ-ARCH-09, REQ-TEST-03, REQ-TEST-04, REQ-TEST-05, REQ-TEST-06, #10

## 맥락
ADR-0005로 Kafka와 app-sender가 생기면서 ADR-0002의 모듈 구성에 세 가지 빈자리가 드러났다.
- **Redis 코드의 자리가 없다.** Redis는 수집 중복 판정(REQ-COL-10), 통계 캐시(REQ-STAT-23), KIS 토큰(REQ-STAT-33), LLM 비용 카운터(REQ-SUM-11), 토큰 버킷과 지연 큐(REQ-SND-11, REQ-SND-12)에서 쓴다. module은 common과 domain만 참조할 수 있어(REQ-ARCH-05) 포트 구현을 둘 곳이 필요하다.
- **Kafka를 clients에 두면 규칙과 어긋난다.** clients는 외부 HTTP API 계층이고 REQ-TEST-03은 모든 client에 녹화 응답 기반 WireMock 계약 테스트를 요구한다. Kafka와 Redis는 HTTP가 아니라 이 규칙을 지킬 수 없다.
- **아키텍처 테스트가 일부만 본다.** REQ-TEST-04는 ArchUnit을 `app-server/src/test`에 두는데, 그 클래스패스에는 app-sender와 module-sender가 없다.

## 결정
- **Redis 포트 구현은 persistence에 둔다.** Redis도 우리가 소유하는 상태 저장소로 본다. 저장소 테스트(REQ-TEST-05)의 Testcontainers에 Redis를 더한다
- **새 어댑터 계층 `messaging`을 둔다.** persistence와 같은 층이며 common과 domain만 참조한다. Kafka 발행 포트 구현, Avro 스키마(.avsc), 생성 클래스, Schema Registry 직렬화, Avro → domain record 변환, 역직렬화 실패 처리(`ErrorHandlingDeserializer`)와 DLT 설정을 담는다. 루트 패키지는 `com.bayes.messaging`
- 수신 리스너(`@KafkaListener`, 수동 커밋)는 app-sender에 둔다. messaging이 바꾼 domain record로 module-sender 서비스를 부르고, 처리가 끝나면 커밋한다 (messaging은 module을 참조할 수 없다)
- persistence와 messaging은 서로 참조하지 않는다. 지연 큐(ZSET)는 persistence가 domain record를 JSON으로 직렬화해 저장하고, Avro 타입을 쓰지 않는다
- clients는 외부 HTTP API(DART, KIS, 텔레그램, LLM)만 담는다. REQ-TEST-03의 대상이 그대로 맞는다
- **아키텍처 테스트는 테스트 전용 모듈 `architecture-test`에 둔다.** 모든 프로젝트를 의존해 ArchUnit 규칙을 한 곳에서 검사한다. 실행 단위가 늘어도 자동으로 덮인다
- 모듈과 프로젝트 이름은 `client-*`, `module-*`, `app-*` 접두사를 유지한다. `modules/module-sender`와 `apps/app-sender`처럼 계층이 달라도 마지막 이름이 겹치면 Gradle이 같은 좌표(group:name)로 보는 문제를 피한다
- 의존 방향: apps → (modules, persistence, messaging, clients), modules → domain, persistence → domain, messaging → domain, clients → domain. 모두 common을 참조할 수 있다. architecture-test는 테스트 범위에서 모든 프로젝트를 참조한다

### 레포 구조
```
common/  domain/  persistence/  messaging/
clients/{client-dart, client-kis, client-telegram, client-llm}
modules/{module-collector, module-classifier, module-stats, module-summary, module-notifier, module-sender, module-web}
apps/{app-server, app-sender, app-batch}
architecture-test/
build-logic/  gradle/libs.versions.toml  research/  infra/
```

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| Redis를 persistence에 | 경계 설정 변경 없음, 상태 저장소가 한곳에 | persistence 의존이 늘어남 | 채택 |
| `clients/client-redis` | 외부 시스템으로 분리 | WireMock 계약 테스트(REQ-TEST-03)를 못 해 규칙 예외가 생김 | 기각 |
| 새 `persistence-redis` 모듈 | JPA와 Redis 의존 분리 | 모듈과 경계 줄이 늘어나는데 얻는 것이 작음 | 기각 |
| Kafka를 새 messaging 계층에 | clients를 HTTP 전용으로 유지 | 경계 설정 한 줄, REQ-ARCH-03 문구 변경 | 채택 |
| `clients/client-kafka` (ADR-0005 초안) | 계층이 늘지 않음 | REQ-TEST-03에 예외를 두고 Schema Registry 호환성 테스트로 대신해야 함 | 기각 |
| architecture-test 전용 모듈 | 규칙이 한 곳, 모든 실행 단위를 덮음 | 테스트 전용 모듈 하나 추가 | 채택 |
| 각 app의 `src/test`에 나눠 둠 | 모듈이 늘지 않음 | 규칙 코드가 세 곳에 중복되거나 공유 fixture가 필요 | 기각 |
| 접두사 없이 `clients/dart`, `modules/sender` | 경로가 짧음 | `module-sender`와 `app-sender` 이름 충돌, jar와 IDE 목록에서 구분이 어려움, 규칙 파일과 REQ의 경로를 모두 고쳐야 함 | 기각 |

## 영향
- ADR-0002: 모듈 목록과 의존 허용표 확장 (대체하지 않음)
- ADR-0005: Kafka 구현 위치를 `clients/kafka`에서 `messaging`으로, 지연 큐 직렬화 주체를 persistence로 정정
- `harness/boundaries.conf`: `messaging :common,:domain`, `architecture-test *` 추가
- REQ: ARCH-03(의존 방향에 messaging), ARCH-05(module은 messaging도 참조하지 않는다), ARCH-07(messaging도 modules를 참조하지 않고, persistence와 messaging은 서로 참조하지 않는다), ARCH-09(루트 패키지에 `com.bayes.messaging`), TEST-04(위치를 `architecture-test/src/test`로), TEST-05(Redis 추가), TEST-06(`app-sender/src/integrationTest` 추가, Kafka와 Schema Registry Testcontainers)
- 규칙: `.claude/rules/persistence.md`에 Redis 포함 여부 반영, messaging 규칙 파일은 골격 이슈에서 만든다
- 명세 §3, §4, §7.6 수정 (Notion, 사용자) 후 `sync-spec`
