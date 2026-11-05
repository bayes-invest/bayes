# 0005. 발송기 분리와 Kafka 발송 큐

- 상태: 채택
- 날짜: 2026-11-05
- 관련: OQ-16, OQ-17, OQ-18, OQ-19, ADR-0002, ADR-0003, ADR-0004, REQ-ARCH-01, REQ-SND-04~07, REQ-SND-12, REQ-SND-13, REQ-SND-18, REQ-SND-21, REQ-SND-28, REQ-OPS-06, #10

## 맥락
학습과 실서비스를 함께 목표로 메시지 큐를 들이기로 했다. 그런데 모듈 간 이벤트(수집 → 분류 → 요약 → 발송)는 전부 app-server 한 프로세스 안에서 흐르고,
유실 방지는 처리 단계와 복구 스케줄러(ADR-0003)가 이미 맡는다. 모듈 간 이벤트에 Kafka를 넣으면 얻는 것 없이 운영 부담만 는다.
MQ가 실제로 일하는 곳은 발송 큐다(생산과 소비 속도 차이, 메시지 단위 전달 보장, 재시작 복구). 그래서 발송기를 별도 실행 단위로 떼어 프로세스 경계를 만들고, 그 사이를 Kafka로 잇는다.

## 결정

### 실행 단위와 모듈
- 실행 단위는 app-server(상시), app-batch(cron), **app-sender(상시)** 세 bootJar
- 발송을 둘로 나눈다
  - `modules/module-notifier` (app-server): 대상 선정(REQ-SND-01~03), 메시지 조립과 렌더링(REQ-SND-22~26), 발행 포트 호출
  - `modules/module-sender` (app-sender): 소비, 토큰 버킷, 전송, `send_log` 기록(REQ-SND-05~21)
- `clients/kafka`: Avro 스키마(.avsc), 생성 클래스, 직렬화, 발행 포트 구현
- domain에는 발행 포트와 일반 record(수신자별 메시지)만 둔다. Avro 타입은 domain과 module에 들어가지 않는다 (REQ-ARCH-04, REQ-ARCH-05)
- 수신 리스너는 app-sender에 둔다. Avro → domain record로 바꾼 뒤 module-sender 서비스를 부른다 (client는 module을 참조하지 않는다, REQ-ARCH-07)
- 루트 패키지: `com.bayes.sender`, `com.bayes.client.kafka`, `com.bayes.app.sender` (REQ-ARCH-09 규약 안)
- `harness/boundaries.conf`의 `apps/*`, `modules/*`, `clients/*` 줄이 새 모듈을 덮으므로 경계 설정은 바꾸지 않는다

### 토픽과 메시지 (OQ-16, OQ-18)
- 토픽 `notify.outbound`에 **수신자별 완성 메시지**를 싣는다. 지금 명세의 "조립 후 적재" 경계(REQ-SND-04)를 Redis Stream에서 Kafka로 옮긴 것이다
- 이 메시지는 프로세스 사이의 발송 명령이다. ADR-0003의 "모듈 간 이벤트에는 식별자만" 원칙은 프로세스 안 이벤트에 그대로 적용하고, 이 토픽은 예외로 둔다 (받는 쪽이 공시, 요약, 통계를 다시 읽지 않게 하려는 것)
- 메시지 필드: rcept_no, destination_type, chat_id, 렌더링된 본문, first_seen_at(REQ-SND-17 지연 계산용)
- 파티션 키는 chat_id (채널은 채널 식별자). 같은 수신자의 순서를 지킨다
- 형식은 **Avro + Schema Registry**. 호환성 모드는 `FULL_TRANSITIVE`로 두어 두 프로세스를 어느 순서로 배포해도 읽을 수 있게 한다 (기본값이 있는 필드만 추가, 삭제)
- 실패가 끝난 메시지는 `notify.outbound.dlt`로 보낸다
- Kafka: KRaft 단일 브로커, 복제 1, 보존 7일, 생산자 `acks=all`과 멱등 생산자

### 유실 방지 (OQ-17)
- 아웃박스를 두지 않는다. app-server는 공시 하나의 수신자별 메시지를 전부 동기 발행하고 브로커 확인을 받은 뒤에 `COMPLETED`로 바꾼다
- 중간에 죽으면 처리 단계가 남아 복구 스케줄러(ADR-0003)가 다시 조립하고 발행한다. 중복은 `send_log` UNIQUE(REQ-SND-14~16)가 걸러 SENDING 상태였던 건에서만 생긴다 (REQ-SND-28)
- 소비자는 처리(성공, 영구 실패, 지연 큐 이동)가 끝난 뒤 오프셋을 커밋한다. 재시작하면 커밋 안 된 메시지부터 다시 읽는다 (REQ-SND-07의 `XPENDING` 재처리를 대신함)

### 지연 재시도 (OQ-19)
- 토큰 부족, EXTERNAL_RATE_LIMITED의 retryAfter, EXTERNAL_UNAVAILABLE 재시도는 지금처럼 Redis ZSET `notify:delayed`(score = 재시도 시각)에 둔다
- 1초마다 만기된 메시지를 `notify.outbound`로 다시 발행한다 (REQ-SND-13)
- 토큰 버킷(REQ-SND-08~11)과 LLM 비용 카운터는 Redis에 남는다. 전역 버킷은 app-server의 봇 응답과 app-sender가 공유한다

### 봇
- Webhook 수신과 명령 응답은 app-server에 그대로 둔다 (REQ-BOT-12). 명령 처리에 구독자와 관심종목 쓰기가 필요해서, 발송기로 옮기면 아래 DB 권한 축소가 깨진다

### DB 접근
- app-sender는 같은 DB에 **전용 계정**으로 붙는다. 권한은 `send_log` 읽기와 쓰기, `subscriber.active` 갱신만
- Flyway 마이그레이션은 app-server 계정만 실행한다

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| Kafka 미도입 (ADR-0003 + Redis Streams 유지) | 가장 단순 | 학습 목표를 채우지 못함 | 기각 |
| 모듈 간 이벤트를 전부 Kafka로 (프로세스 하나) | 이벤트 흐름 전체에 Kafka 경험 | 프로세스 경계가 없어 실익이 거의 없고 아웃박스와 운영 부담만 늘어남 | 기각 |
| 공시 단위 이벤트(식별자)만 발행, 발송기가 조립까지 | ADR-0003 원칙과 일치 | 발송기가 공시, 요약, 통계, 구독자를 넓게 읽어야 하고 수신자별 재시도용 내부 큐가 하나 더 필요 | 기각 |
| 트랜잭셔널 아웃박스 | 발행 유실이 가장 적음 | 처리 단계와 복구 스케줄러, `send_log` 멱등이 이미 같은 보장을 줌. 같은 문제를 두 장치로 풀게 됨 | 기각 |
| 재시도 토픽 계층 (5초, 30초, 5분) | Kafka다운 방식 | retryAfter처럼 가변 지연이 계층에 맞춰 반올림됨. 채팅별 1초당 1건 때문에 잦은 토큰 부족이 토픽을 계속 오감 | 기각 |
| 소비자 정지 후 대기 | 단순 | 같은 파티션의 다른 수신자까지 막힘 | 기각 |
| JSON + schemaVersion | 컨테이너가 늘지 않음 | 계약 검사를 코드 규율에 맡김 | 기각 (Avro 학습과 계약 검사를 택함) |
| Avro 생성 클래스를 새 contracts 모듈에 두고 module이 직접 사용 | 변환 코드가 없음 | 경계 설정과 REQ-ARCH-03, 05 변경, 비즈니스 모듈이 직렬화 기술에 묶임 | 기각 |
| 전체 MSA (수집, 분류, 요약, 발송 전부 분리) | MSA 전체 경험 | JVM 4~5개로 메모리 예산(ADR-0004) 초과, DB를 공유하는 분산 모놀리스가 됨 | 기각 |

## 영향
- ADR-0002: 모듈 목록에 `module-sender`, `clients/kafka`, `app-sender` 추가 (대체하지 않음)
- ADR-0003: 프로세스 안 이벤트와 복구 경로는 그대로. 발송 단계의 `COMPLETED` 전이 조건이 "Redis 적재 완료"에서 "Kafka 발행 확인"으로 바뀐다 (대체하지 않음)
- REQ: ARCH-01(실행 단위 3개), SND-04(Kafka 토픽), SND-05(Kafka 소비자, 처리 후 커밋), SND-07(오프셋 기반 재처리), SND-12와 13(만기 시 토픽 재발행), SND-18과 21(지연 큐 문구), SND-28(유지, 검증 대상 확대), OPS-06(소비자 지연과 지연 큐 크기)
- 규칙: `.claude/rules/client.md`의 토큰 버킷 문구, `CLAUDE.md` 기술 스택에 Kafka와 Avro
- 테스트: 통합 테스트에 Kafka와 Schema Registry Testcontainers 추가 (REQ-TEST-06 갱신은 발송 단계 계획에서)
- 명세 §3, §13 수정 (Notion, 사용자) 후 `sync-spec`
