# 0005. 발송기 분리와 Kafka 발송 큐

- 상태: 일부 대체됨(→ 0007): 세 bootJar
- 날짜: 2026-11-05
- 관련: OQ-12, OQ-16, OQ-17, OQ-18, OQ-19, ADR-0002, ADR-0003, ADR-0004, ADR-0006, REQ-ARCH-01, REQ-SND-04~07, REQ-SND-12, REQ-SND-13, REQ-SND-18, REQ-SND-21, REQ-SND-28, REQ-OPS-06, REQ-OPS-15, #10

## 맥락
학습과 실서비스를 함께 목표로 메시지 큐를 들이기로 했다. 그런데 모듈 간 이벤트(수집 → 분류 → 요약 → 발송)는 전부 app-server 한 프로세스 안에서 흐르고,
유실 방지는 처리 단계와 복구 스케줄러(ADR-0003)가 이미 맡는다. 모듈 간 이벤트에 Kafka를 넣으면 얻는 것 없이 운영 부담만 는다.
MQ가 실제로 일하는 곳은 발송 큐다(생산과 소비 속도 차이, 메시지 단위 전달 보장, 재시작 복구). 그래서 발송기를 별도 실행 단위로 떼어 프로세스 경계를 만들고, 그 사이를 Kafka로 잇는다.

> 표기: **(제안)**은 에이전트가 정한 세부값으로, 구현 이슈에서 확정한다. 표시가 없는 항목은 사용자가 확정했다.

## 결정

### 실행 단위와 모듈
- 실행 단위는 app-server(상시), app-batch(cron), **app-sender(상시)** 세 bootJar
- 발송을 둘로 나눈다
  - `modules/module-notifier` (app-server): 대상 선정(REQ-SND-01~03), 메시지 조립과 렌더링(REQ-SND-22~26), 발행 포트 호출
  - `modules/module-sender` (app-sender): 소비, 토큰 버킷, 전송, `send_log` 기록(REQ-SND-05~21)
- `messaging`: Avro 스키마(.avsc), 생성 클래스, 직렬화, 발행 포트 구현 (위치는 ADR-0006. 초안의 `clients/kafka`에서 옮김)
- domain에는 발행 포트와 일반 record(수신자별 메시지)만 둔다. Avro 타입은 domain과 module에 들어가지 않는다 (REQ-ARCH-04, REQ-ARCH-05)
- 수신 리스너(`@KafkaListener`, 수동 커밋)는 app-sender에 둔다. messaging이 Avro → domain record로 바꾸고 역직렬화 실패와 DLT를 처리하며, app-sender가 module-sender 서비스를 부르고 처리가 끝나면 커밋한다 (어댑터 계층은 module을 참조하지 않는다, REQ-ARCH-07, ADR-0006)
- 루트 패키지: `com.bayes.sender`, `com.bayes.messaging`, `com.bayes.app.sender`
- `harness/boundaries.conf`는 ADR-0006에서 messaging 줄을 더한다

### 토픽과 메시지 (OQ-16, OQ-18)
- 토픽 **(제안)** `notify.outbound`에 **수신자별 완성 메시지**를 싣는다. 지금 명세의 "조립 후 적재" 경계(REQ-SND-04)를 Redis Stream에서 Kafka로 옮긴 것이다
- 이 메시지는 프로세스 사이의 발송 명령이다. ADR-0003의 "모듈 간 이벤트에는 식별자만" 원칙은 프로세스 안 이벤트에 그대로 적용하고, 이 토픽은 예외로 둔다 (받는 쪽이 공시, 요약, 통계를 다시 읽지 않게 하려는 것)
- 메시지 필드 **(제안)**: rcept_no, destination_type, chat_id, 렌더링된 본문, first_seen_at(REQ-SND-17 지연 계산용), retry_attempt(기본값 0, REQ-SND-21 판정용)
- 파티션 키는 chat_id (채널은 채널 식별자). 같은 수신자의 메시지는 한 소비자에서 차례로 처리되어 `send_log` 충돌 판정이 경합하지 않는다. 전송 순서는 보장하지 않는다 (지연 큐를 거친 메시지는 뒤 메시지보다 늦게 나갈 수 있다)
- 형식은 **Avro + Schema Registry**. 호환성 모드는 **(제안)** `FULL_TRANSITIVE`로 두어 두 프로세스를 어느 순서로 배포해도 읽을 수 있게 한다 (기본값이 있는 필드만 추가, 삭제)
- Kafka: KRaft 단일 브로커, 복제 1, 생산자 `acks=all`과 멱등 생산자, 보존 **(제안)** 7일

### 발행 (OQ-17)
- 아웃박스를 두지 않는다
- app-server는 공시 하나의 수신자별 메시지를 **DB 트랜잭션 밖에서** 전부 동기 발행하고, 모두 브로커 확인을 받으면 새 트랜잭션에서 낙관적 잠금으로 `SUMMARIZED → COMPLETED`로 바꾼다
- 중간에 죽으면 처리 단계가 남아 복구 스케줄러(ADR-0003)가 다시 조립하고 발행한다. 중복은 `send_log` UNIQUE(REQ-SND-14~16)가 걸러 SENDING 상태였던 건에서만 생긴다 (REQ-SND-28)
- **브로커 발행 실패는 `retry_count`를 올리지 않는다.** Kafka가 오래 내려가도 공시가 재시도 3회를 소진해 FAILED로 끝나지 않게 한다. 이런 정체 건은 복구 대상의 나이 상한(OQ-12)을 넘을 때 FAILED와 관리자 알림. 상한 값은 OQ-12가 해결될 때까지 정하지 않는다 (발송 단계 구현은 OQ-12에 막힌다)

### 소비
- app-sender는 **단일 스레드 소비자**로 읽는다 (REQ-SND-05)
- 처리(성공, 영구 실패, 지연 큐 이동)가 끝난 뒤 오프셋을 커밋한다. 재시작하면 커밋 안 된 메시지부터 다시 읽는다 (REQ-SND-07의 `XPENDING` 재처리를 대신함)
- 역직렬화에 실패한 메시지(독성 메시지)는 `ErrorHandlingDeserializer`로 받아 DLT **(제안)** `notify.outbound.dlt`에 원본 바이트로 보내고 오프셋을 커밋한다. 같은 오프셋에서 무한 반복해 파티션을 막지 않게 한다 (REQ-SND-06)
- DLT 대상: 역직렬화 실패, REQ-SND-21의 재시도 소진. BLOCKED, BAD_RESPONSE는 `send_log` 기록만 하고 DLT에 넣지 않는다
- DLT는 자동 소비하지 않는다. 관리자 알림 뒤 수동으로 확인한다. 보존 기간은 본 토픽과 같다

### 지연 재시도 (OQ-19)
- 토큰 부족, EXTERNAL_RATE_LIMITED의 retryAfter, EXTERNAL_UNAVAILABLE 재시도는 지금처럼 Redis ZSET `notify:delayed`(score = 재시도 시각)에 둔다
- ZSET 항목은 persistence가 domain record를 JSON으로 직렬화해 저장한다. Avro 타입은 쓰지 않는다 (persistence와 messaging은 서로 참조하지 않는다, ADR-0006)
- **(제안)** 1초마다 만기된 항목을 읽어 `notify.outbound`에 동기 발행하고, **브로커 확인을 받은 뒤 ZREM**한다. 반대 순서면 발행 전에 죽을 때 메시지가 사라진다. 이 순서로 생기는 중복 발행은 `send_log`가 거른다 (REQ-SND-13)
- 토큰 버킷(REQ-SND-08~11)과 LLM 비용 카운터는 Redis에 남는다. 전역 버킷은 app-server의 봇 응답과 app-sender가 공유한다

### 내구성의 범위
- 보장 범위는 **프로세스 장애**(app-server, app-sender의 강제 종료와 재시작)다. REQ-SND-28은 이 범위에서 성립한다
- **호스트 장애**(전원 차단, 커널 패닉)는 범위 밖이다. 복제 1 브로커의 `acks=all`은 페이지 캐시 기록까지만 보장하고, Redis AOF 기본값(`appendfsync everysec`)은 최대 1초를 잃을 수 있다. 공용 서버 디스크 사용률이 높아 fsync 강제로 쓰기를 늘리지 않는다

### 봇
- Webhook 수신과 명령 응답은 app-server에 그대로 둔다 (REQ-BOT-12). 명령 처리에 구독자와 관심종목 쓰기가 필요해서, 발송기로 옮기면 아래 DB 권한 축소가 깨진다

### 접근 통제와 개인정보
- Kafka와 Schema Registry는 우리 전용 Docker 네트워크(`internal: true`)에만 두고 외부 포트를 열지 않는다 (ADR-0004). 다른 프로젝트 컨테이너는 접근할 수 없다. 구현 이슈의 compose 점검 항목에 넣는다
- SASL과 ACL은 두지 않는다. 같은 네트워크에는 우리 컨테이너만 있고, docker 권한자는 root와 같아 인증이 있어도 컨테이너 안에서 무엇이든 읽을 수 있다
- 토픽에는 chat_id와 본문의 사본이 보존 기간 동안 남는다. 구독을 해지한 사용자의 chat_id는 보존 기간이 지나면 사라진다
- 생산자, 소비자, DLT 처리 코드의 로그에는 chat_id를 뒤 4자리로만 남기고 메시지 본문은 남기지 않는다. 예외 메시지에 레코드를 붙이지 않는다 (REQ-OPS-15의 검증 대상에 포함)

### DB 접근
- app-sender는 같은 DB에 **전용 계정**으로 붙는다. 권한은 컬럼 단위로 준다
  - `send_log`: SELECT, INSERT, UPDATE
  - `subscriber`: SELECT(id, chat_id, active), UPDATE(active). WHERE 절이 읽는 컬럼에 SELECT 권한이 필요하다. chat_id는 메시지에 이미 있어 권한이 실제로 넓어지지 않는다
- Flyway 마이그레이션은 app-server 계정만 실행한다 **(제안)**

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| Kafka 미도입 (ADR-0003 + Redis Streams 유지) | 가장 단순 | 학습 목표를 채우지 못함 | 기각 |
| 모듈 간 이벤트를 전부 Kafka로 (프로세스 하나) | 이벤트 흐름 전체에 Kafka 경험 | 프로세스 경계가 없어 실익이 거의 없고 아웃박스와 운영 부담만 늘어남 | 기각 |
| 공시 단위 이벤트(식별자)만 발행, 발송기가 조립까지 | ADR-0003 원칙과 일치 | 발송기가 공시, 요약, 통계, 구독자를 넓게 읽어야 하고 수신자별 재시도용 내부 큐가 하나 더 필요 | 기각 |
| 트랜잭셔널 아웃박스 | 발행 유실이 가장 적음 | 처리 단계와 복구 스케줄러, `send_log` 멱등이 이미 같은 보장을 줌. 같은 문제를 두 장치로 풀게 됨 | 기각 |
| 발행 실패도 retry_count에 포함 | 기존 복구 규칙 그대로 | Kafka가 15분 넘게 내려가면 그동안의 공시가 전부 FAILED로 끝나 다시 발송되지 않음 | 기각 |
| 재시도 토픽 계층 (5초, 30초, 5분) | Kafka다운 방식 | retryAfter처럼 가변 지연이 계층에 맞춰 반올림됨. 채팅별 1초당 1건 때문에 잦은 토큰 부족이 토픽을 계속 오감 | 기각 |
| 소비자 정지 후 대기 | 단순 | 같은 파티션의 다른 수신자까지 막힘 | 기각 |
| fsync 강제 (`log.flush.interval.messages=1`, `appendfsync always`) | 호스트 장애에도 유실 없음 | 디스크 96% 공용 서버에서 쓰기 증가 | 기각 (호스트 장애는 범위 밖) |
| Kafka SASL + ACL | 네트워크 안에서도 생산자, 소비자 제한 | 전용 네트워크에 우리 컨테이너만 있고, docker 권한자에게는 효과가 없음. 설정 부담이 큼 | 기각 |
| JSON + schemaVersion | 컨테이너가 늘지 않음 | 계약 검사를 코드 규율에 맡김 | 기각 (Avro 학습과 계약 검사를 택함) |
| Avro 생성 클래스를 새 contracts 모듈에 두고 module이 직접 사용 | 변환 코드가 없음 | REQ-ARCH-05 변경, 비즈니스 모듈이 직렬화 기술에 묶임 | 기각 |
| 전체 MSA (수집, 분류, 요약, 발송 전부 분리) | MSA 전체 경험 | JVM 4~5개로 메모리 예산(ADR-0004) 초과, DB를 공유하는 분산 모놀리스가 됨 | 기각 |

## 영향
- ADR-0002: 모듈 목록에 `module-sender`, `messaging`, `app-sender` 추가 (대체하지 않음, 구성은 ADR-0006)
- ADR-0003: 프로세스 안 이벤트, 처리 단계, 복구 경로는 그대로 (대체하지 않음). 발송 단계에서는 브로커 발행 실패를 재시도 횟수에서 뺀다
- REQ-SND-04: COMPLETED 조건이 "Redis 적재 완료"에서 "Kafka 발행 확인"으로 바뀐다
- REQ: ARCH-01(실행 단위 3개), SND-05(Kafka 소비자, 처리 후 커밋), SND-06(독성 메시지 포함), SND-07(오프셋 기반 재처리), SND-12와 13(만기 시 토픽 재발행, 발행 확인 후 ZREM), SND-18과 21(지연 큐 문구, retry_attempt), SND-28(프로세스 장애 범위로 명시), OPS-06(소비자 지연과 지연 큐 크기), OPS-15(Kafka 처리 코드 로그 포함)
- 규칙: `.claude/rules/client.md`의 토큰 버킷 문구, `CLAUDE.md` 기술 스택에 Kafka와 Avro
- 테스트: 통합 테스트에 Kafka와 Schema Registry Testcontainers 추가 (REQ-TEST-06 갱신은 발송 단계 계획에서)
- 명세 §3, §13 수정 (Notion, 사용자) 후 `sync-spec`
