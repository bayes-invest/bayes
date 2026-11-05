# [PLAN-10] 발송기 분리와 Kafka 발송 큐 도입 결정

> 이슈: #10
> 브랜치: docs/10-notifier-split-kafka
> 크기: L
> 요구사항: REQ-ARCH-01, REQ-SND-04, REQ-SND-05, REQ-SND-06, REQ-SND-07, REQ-SND-12, REQ-SND-13, REQ-SND-18, REQ-SND-21, REQ-SND-28, REQ-OPS-06, REQ-OPS-10, REQ-OPS-11, REQ-OPS-12, REQ-OPS-13, REQ-OPS-14, REQ-OPS-15, REQ-OPS-17, REQ-NFR-05, REQ-ARCH-03, REQ-ARCH-05, REQ-ARCH-07, REQ-ARCH-09, REQ-TEST-04, REQ-TEST-05, REQ-TEST-06
> 진행: write-plan ✔ 11-05 / PR #11 머지 / 다음: 사용자 Notion 명세 수정 → sync-spec → 규칙, CLAUDE.md 갱신

## 목표
배포처가 동아리 공용 서버로 정해지고 학습과 실서비스를 함께 목표로 하면서, 발송기를 별도 실행 단위로 떼고 app-server와의 사이를 Kafka로 잇는다.
이 결정에 따른 모듈 구성 확장(ADR-0006: messaging 계층, Redis 위치, architecture-test)도 함께 다룬다. 이 이슈는 코드를 쓰지 않는다. 구현 전에 결정을 ADR, 열린 질문, 명세 수정안, 규칙 파일로 고정한다. 구현은 골격과 발송 단계의 feat 이슈가 맡는다.

## 영향 범위
### 신규 파일
- `docs/adr/0004-deploy-club-server.md` - 배포 환경: 동아리 서버, 자원 예산과 컨테이너별 메모리 한도, 관측 스택, ELK는 로컬 학습, 운영진 확인 결과
- `docs/adr/0005-sender-process-and-kafka.md` - 발송기 분리와 Kafka: 실행 단위, 모듈 분할, 토픽 계약, 유실 방지, 지연 재시도, 봇 위치
- `docs/adr/0006-module-layout-messaging-redis.md` - 모듈 구성 확장: messaging 계층, Redis는 persistence, architecture-test 모듈, 접두사 유지

### 수정 파일
- `docs/adr/README.md` - 목록에 0004, 0005 추가. 0002, 0003은 대체하지 않고 0005의 "영향"에서 확장 관계를 적었다
- `.claude/spec/open-questions.md` - OQ-16~19 등록 후 `해결(ADR-0005)`, OQ-20(관측) 열림으로 등록
- `.claude/spec/requirements.md` - 직접 고치지 않는다. 사용자가 Notion 명세를 고친 뒤 `sync-spec`이 갱신한다 (명세 확정 전 단계, `.claude/spec/README.md`)
- `.claude/rules/client.md` - 19행 "발송 대기열과 함께 움직임" 문구를 Kafka 구조에 맞게 수정
- `.claude/rules/compliance.md` - D1 결과에 따라 사용자 노출 문구 경로 확인 (조립이 module-notifier에 남으면 변경 없음)
- `harness/boundaries.conf` - `messaging :common,:domain`, `architecture-test *` 추가 (ADR-0006)
- `CLAUDE.md` - 기술 스택 줄에 Kafka, Avro, Schema Registry 추가

## 구현 계획
> 문서 작업이라 모듈 순서 대신 결정 → 기록 → 명세 → 규칙 순서로 둔다.

1. **결정 확정** (아래 "결정 필요" D1~D8): 사용자와 하나씩 확정한다
2. **ADR-0004 배포 환경** - write-plan에서 작성 완료, 운영진 답이 오면 전제 조건 표 갱신 (REQ-OPS-11, REQ-OPS-12, REQ-OPS-13, REQ-NFR-05)
   - 실측 근거: CentOS 7, 4코어, 쓸 수 있는 메모리 5.0G, 디스크 96%(미사용 이미지 22.2G), load 0.45, 스왑 활동 없음 (2026-11-05)
   - 컨테이너별 `mem_limit` 예산: app-server, app-sender, postgres, redis, kafka, (관측)
   - 포트 정책: Kafka, Postgres, Redis는 `ports` 없이 내부 네트워크만
   - 전제 조건: 운영진 디스크 정리 완료 전에는 배포하지 않는다
   - 대안 기록: EC2(A안 월 약 9~10만 원, ELK 통합안 월 약 18~19만 원, 추정치), ELK 운영 배치 기각 사유
3. **ADR-0005 발송기 분리와 Kafka** - write-plan에서 작성 완료 (REQ-ARCH-01, REQ-SND-04~07, REQ-SND-12, REQ-SND-13, REQ-SND-18, REQ-SND-21, REQ-SND-28, REQ-OPS-06)
   - 실행 단위 3개: app-server(상시), app-batch(cron), app-sender(상시)
   - 모듈 분할, 토픽 이름과 파티션 키, 메시지 계약, 유실 방지, 지연 재시도, DLT, 봇 위치 (D1~D6 결과)
   - Kafka 구성: KRaft 단일 브로커, 복제 1, 보존 기간, 힙 512MB
   - 대안 기록: Kafka 미도입(단일 프로세스라 실익 작음), 모듈 간 이벤트 전부 Kafka(기각), 전체 MSA(메모리 초과로 기각)
4. **열린 질문 정리**: OQ-16~19 해결(ADR-0005), OQ-20 열림 - write-plan에서 완료
5. **명세 수정안 작성**: Notion 기능 명세서 §3, §13, §15에 넣을 문장을 이 계획서 아래 "명세 수정안" 절에 초안으로 쓴다. 사용자가 Notion에 반영
6. **`sync-spec`**: 사용자가 Notion을 고친 뒤 추적표 갱신. 바뀌는 행은 의미가 달라지면 새 ID와 옛 행 `폐기`
7. **규칙과 문서 갱신**: `client.md`, `persistence.md`(Redis 포함), `CLAUDE.md` 기술 스택(Kafka, Avro, Schema Registry)과 절대 규칙 F 문구(파일 마운트 경로 포함), `.claude/spec/secret-convention.md`(보관 위치 표를 파일 마운트로), 시크릿 차단 범위(`pre-file.sh`)에 마운트 디렉터리 포함. REQ-OPS-17이 `sync-spec`으로 바뀐 뒤에 한다
8. **운영진 확인 결과 기록**: 디스크 정리, 외부 HTTPS, 수익 서비스 규정, 계정 권한, Grafana 권한을 ADR-0004에 남긴다. 답이 없으면 "미확인"으로 남기고 배포 전제 조건에 올린다

## 결정 필요
> 걸리는 기존 열린 질문: 없음. OQ-07(텔레그램 수신 라이브러리)은 라이브러리 선택 문제라 분리와 무관하다. 봇 위치는 D6로 따로 묻는다.

- [x] **D1. 프로세스 경계와 토픽에 싣는 것**
  - A: app-server가 대상 선정과 메시지 조립까지 하고 **수신자별 완성 메시지**를 발행, app-sender는 전송만. 지금 명세 `REQ-SND-04`의 "조립 후 적재" 경계를 그대로 Kafka로 바꾸는 것이라 명세 변경이 가장 작다. module-notifier(조립, app-server) + module-sender(전송, app-sender)로 나눈다
  - B: app-server는 **공시 단위 이벤트(식별자)**만 발행, app-sender가 대상 선정, 조립, 전송 전부. ADR-0003의 "식별자만" 원칙과 맞지만 app-sender가 공시, 요약, 통계, 구독자를 넓게 읽어야 하고 수신자별 재시도를 위해 내부 큐가 하나 더 필요하다
  - 추천: **A**. 수신자별 메시지는 프로세스 사이 "발송 명령"이라 ADR-0003의 모듈 간 이벤트 원칙과 별개로 둔다는 점을 ADR-0005에 적는다
  - **결정: A (수신자별 완성 메시지, module-notifier 조립 + module-sender 전송). ADR-0005, OQ-16**
- [x] **D2. app-sender의 DB 접근 범위**
  - A: 같은 DB, 같은 계정
  - B: 같은 DB, **전용 계정**. `send_log` 읽기/쓰기, `subscriber.active` 갱신만 허용
  - 추천: **B** (D1이 A일 때 필요한 테이블이 이 둘뿐이다. 공용 서버라 권한을 좁혀 둘 가치가 크다)
  - **결정: B (전용 계정, `send_log`와 `subscriber.active`만). ADR-0005, OQ-16**
- [x] **D3. 발행 유실 방지**
  - A: **처리 단계 기반 재발행**. 수신자별 메시지를 `acks=all`로 동기 발행하고 전부 확인된 뒤에 COMPLETED. 중간에 죽으면 단계가 남아 복구 스케줄러(ADR-0003)가 다시 조립, 발행하고 중복은 `send_log` UNIQUE(`REQ-SND-14`, `15`)가 막는다
  - B: **트랜잭셔널 아웃박스**. 같은 트랜잭션에 outbox 행을 쓰고 릴레이가 발행. 테이블, 릴레이, 정리 작업이 생긴다
  - 추천: **A**. 이미 있는 복구 경로와 멱등 소비로 같은 보장을 얻는다. 앞선 대화에서 "아웃박스가 꼭 필요하다"고 했던 판단을 정정한다: 단계 컬럼과 `send_log` 멱등이 있으면 필수는 아니다. 학습 목적으로 B를 고를 수 있지만 같은 문제를 두 번 푸는 구조가 된다
  - **결정: A (처리 단계 기반 재발행, 아웃박스 없음). ADR-0005, OQ-17**
- [x] **D4. 지연 재시도 (토큰 부족, retryAfter, 일시 장애)**
  - A: **지연은 Redis ZSET에 그대로**. 만기되면 Kafka 토픽으로 다시 발행. 영구 실패는 DLT. `REQ-SND-12`, `13`은 "스트림으로 되돌린다" → "토픽으로 다시 발행한다"만 바뀐다
  - B: **재시도 토픽 계층**(예: 5초, 30초, 5분)과 DLT. retryAfter처럼 가변 지연은 가장 가까운 계층으로 반올림된다
  - C: 소비자를 멈추고 기다림. 같은 파티션의 다른 수신자까지 막힌다
  - 추천: **A**. 채팅별 1초당 1건 버킷 때문에 토큰 부족이 자주 나는데, 이를 재시도 토픽으로 돌리면 토픽 왕복이 과하다
  - **결정: A (Redis ZSET 지연 큐 유지, 만기 시 토픽 재발행, DLT). ADR-0005, OQ-19**
- [x] **D5. 메시지 계약 형식과 버전**
  - A: **JSON + `schemaVersion` 필드**, 필드 추가만 허용(하위 호환). record는 `com.bayes.domain.event`
  - B: Avro + Schema Registry. 계약 검사는 강하지만 컨테이너가 하나 더 늘고(약 0.3~0.5G) 메모리 여유를 깎는다
  - 추천: **A**
  - **결정: B (Avro + Schema Registry, `FULL_TRANSITIVE`). 추가 결정 D5-1: 스키마와 생성 클래스는 `clients/kafka`(이후 ADR-0006에서 `messaging`으로 옮김), domain에는 포트와 일반 record만. 메모리 예산에 schema-registry 0.4G 반영. ADR-0005, OQ-18**
- [x] **D6. 봇 수신 위치**
  - A: Webhook과 명령 응답은 **app-server에 그대로**(`REQ-BOT-12`). 전역 토큰 버킷은 Redis에 있어 두 프로세스가 공유한다
  - B: 봇도 app-sender로. 텔레그램 관련이 한곳에 모이지만 명령 처리에 구독자, 관심종목 쓰기가 필요해 D2의 권한 축소가 깨진다
  - 추천: **A**
  - **결정: A (봇은 app-server). ADR-0005**
- [x] **D7. `REQ-NFR-05` 새 문구**
  - A: "서버 비용을 제외한 외부 API(LLM 등) 월 비용 5만 원 이하"
  - B: 숫자를 비우고 `REQ-PRE-08`(LLM 월 예산 상한)로 넘김
  - 추천: **A**. 기준 숫자를 유지해야 `REQ-GATE-21`(매출이 운영비의 2배 이상) 계산이 가능하다
  - **결정: B (숫자를 비우고 REQ-PRE-08로). REQ-GATE-21의 운영비 기준도 PRE-08 확정 때 함께 정해진다. ADR-0004**
- [x] **D8. 관측 스택**
  - A: 동아리 공용 Grafana, Prometheus, Loki에 붙는다 (권한이 있을 때)
  - B: 우리 전용 Prometheus, Loki, Grafana를 작게(약 0.5G) 띄운다
  - 추천: 운영진 답에 따른다. 알림 규칙 생성 권한이 없거나 다른 멤버가 우리 로그를 볼 수 있으면 **B**. 답이 오기 전까지 ADR-0004에 두 안을 남기고 "운영진 확인 후 확정"으로 둔다
  - **결정: 운영진 확인 후 확정. OQ-20(열림)으로 등록, ADR-0004에 두 안 기록**

### 리뷰 반영 결정 (2026-11-05, logic, spec, security 리뷰 후)
- [x] **K1. Kafka 접근 통제** - 전용 Docker 네트워크만 / SASL + ACL, 추천 전용 네트워크
  - **결정: 전용 Docker 네트워크만. docker 권한자는 root와 같아 SASL로 막을 수 없다. ADR-0005**
- [x] **K2. 호스트 장애 때 유실** - fsync 강제 / 범위 밖 명시, 추천 범위 밖
  - **결정: 호스트 장애는 REQ-SND-28 범위 밖으로 명시. ADR-0005**
- [x] **K3. Kafka 장기 장애 때 FAILED 소진** - 그대로 두고 수동 재처리 / 발행 실패는 retry_count에서 빼고 나이 상한으로, 추천 후자
  - **결정: 발행 실패는 retry_count를 올리지 않고 OQ-12 나이 상한으로 끊는다. ADR-0005**
- [x] **K4. 공용 Alloy 로그 수집** - OQ-20과 배포 전제 조건에 포함
- 문서 보완: 시크릿 경계 절(파일 마운트, 서비스별 분리, 회전 절차, LLM 지출 한도), 네트워크와 노출 절(Webhook 검증, actuator 내부, app-sender 인바운드 없음), 메모리 예산에 app-batch와 리버스 프록시, `MaxRAMPercentage`, 지연 큐 재발행 순서(발행 확인 후 ZREM), 독성 메시지와 DLT 대상, `retry_attempt`, 순서 표현 정정, 트랜잭션 밖 발행, 컬럼 단위 GRANT, 에이전트 제안 값에 **(제안)** 표시, ADR 상태 "명세 반영 대기", OQ-21 신설, 백업 암호화
- 운영 배포 이슈는 ADR-0004 전제 조건 표가 모두 "확인"일 때만 연다 (`gate-check` 항목)

## 검증

> 먼저 테스트 잠금: 해당 없음 (문서 작업. 먼저 쓸 순수 로직 테스트가 없다)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| 전체 | 수동 | 나중 | `harness/scripts/verify-fast.sh` | 금지어, 면책, 모듈 경계, 요구사항 추적, 문서-코드 정합 통과 |
| REQ-ARCH-01 | 수동 | 나중 | `harness/scripts/check-boundaries.sh` | `apps/app-sender`, `modules/module-sender`가 기존 glob으로 덮이는지 확인 |
| 변경 REQ 전체 | 수동 | 나중 | `sync-spec` 결과 | Notion 수정안의 각 문장이 추적표 행으로 반영, 의미가 바뀐 행은 새 ID와 옛 행 `폐기` |
| - | 수동 | 나중 | `docs/adr/README.md` | 0004, 0005 목록 등재, OQ-16~19 `해결(ADR-0005)`, OQ-20 `열림` |

- 구현 검증(Kafka 발행, 재시작 후 미발송 없음 `REQ-SND-28` 등)은 발송 단계 feat 이슈의 계획서에서 다룬다
- 리뷰어: logic-reviewer, spec-reviewer (+ security: 공용 서버 시크릿, DB 계정 분리, 포트 정책)

## 명세 수정안
> 사용자가 Notion 기능 명세서에 옮긴다. 옮긴 뒤 `sync-spec`이 추적표를 갱신한다. 의미가 바뀐 행은 새 ID를 받고 옛 행은 `폐기`.

**§3 구성, §4 모듈 구조**
- 레포 구조에 `messaging`(Kafka 어댑터, Avro 스키마)과 `architecture-test`(테스트 전용) 추가, Redis 포트 구현은 persistence (ADR-0006)
- 의존 방향: apps → (modules, persistence, messaging, clients), modules → domain, persistence → domain, messaging → domain, clients → domain. 모두 common을 참조할 수 있다 (← REQ-ARCH-03)
- module-*은 clients, persistence, messaging, 다른 module을 참조하지 않는다 (← REQ-ARCH-05)
- clients, persistence, messaging은 modules를 참조하지 않고, persistence와 messaging은 서로 참조하지 않는다 (← REQ-ARCH-07)
- 루트 패키지에 `com.bayes.messaging` 추가 (← REQ-ARCH-09)
- 배포 단위는 app-server(상시), app-sender(상시), app-batch(cron) 세 bootJar다. app-sender는 발송 큐를 소비해 텔레그램으로 전송한다 (← REQ-ARCH-01)

**§13 발송**
- 메시지는 app-server가 조립한 뒤 Kafka 토픽 `notify.outbound`(키 chat_id, Avro, Schema Registry `FULL_TRANSITIVE`)에 발행하고, 공시의 모든 메시지가 브로커 확인(`acks=all`)을 받으면 COMPLETED (← REQ-SND-04)
- app-sender는 단일 스레드 소비자로 읽고, 성공, 영구 실패, 지연 큐 이동 중 하나로 처리가 끝난 뒤 오프셋을 커밋한다 (← REQ-SND-05)
- 메시지 단위 예외로 소비 루프가 멈추지 않는다 (REQ-SND-06 유지)
- app-sender가 재시작하면 커밋되지 않은 오프셋부터 다시 처리한다 (← REQ-SND-07)
- 토큰이 없으면 지연 큐(`notify:delayed` ZSET, score = 재시도 시각)로 옮기고 오프셋을 커밋한다 (REQ-SND-12 문구 보완)
- 1초마다 만기된 지연 메시지를 `notify.outbound`로 다시 발행하고, 브로커 확인 뒤 지연 큐에서 지운다 (← REQ-SND-13)
- EXTERNAL_RATE_LIMITED, EXTERNAL_UNAVAILABLE 재시도는 지연 큐를 쓴다 (REQ-SND-18, 21 유지, "스트림" 표현만 수정)
- app-server 또는 app-sender를 강제 종료한 뒤 재시작해도 미발송 메시지가 빠짐없이 전송되고, 중복은 SENDING 상태였던 건에서만 생긴다. 호스트 장애는 범위 밖 (← REQ-SND-28)
- 역직렬화에 실패한 메시지와 REQ-SND-21 재시도를 소진한 메시지만 `notify.outbound.dlt`로 보내고 오프셋을 커밋한다. BLOCKED, BAD_RESPONSE는 `send_log` 기록만 하고 DLT에 넣지 않는다 (REQ-SND-06 보완, 신규)
- Kafka 발행 실패는 재시도 횟수를 올리지 않는다 (신규, OQ-12와 연결)
- app-sender는 전용 DB 계정으로 접속한다. 권한은 `send_log` SELECT, INSERT, UPDATE와 `subscriber`의 SELECT(id, chat_id, active), UPDATE(active)뿐이다 (신규)

**§7.6 테스트**
- 아키텍처 테스트는 `architecture-test/src/test`에 둔다 (← REQ-TEST-04)
- 저장소 테스트는 Testcontainers PostgreSQL, Redis로 `persistence/src/integrationTest`에 둔다. H2 금지 (← REQ-TEST-05)
- 통합 테스트는 `app-server/src/integrationTest`(PostgreSQL, Redis, Kafka, Schema Registry, WireMock)와 `app-sender/src/integrationTest`(Kafka, Schema Registry, PostgreSQL, Redis, WireMock)에 둔다 (← REQ-TEST-06)

**§15 운영**
- 운영은 동아리 공용 서버의 Docker Compose(app-server, app-sender, postgres, redis, kafka, schema-registry, 리버스 프록시). 컨테이너마다 메모리 한도를 두고, 우리 전용 Docker 네트워크에 두며, kafka, schema-registry, postgres, redis는 외부 포트를 열지 않는다 (← REQ-OPS-11, 관측 구성은 OQ-20 확정 후)
- 시크릿은 서비스별 파일로 나눠 파일 마운트로 주입하고(권한 600), 레포에는 예시 파일만 둔다 (← REQ-OPS-17)
- PostgreSQL 백업은 암호화해 서버 밖에 보관한다 (REQ-OPS-14 보완)
- 배포는 이미지 교체(`docker compose pull && up -d app-server app-sender`) (← REQ-OPS-13)
- `notifier.queue.pending` → `sender.consumer.lag`(소비자 지연)과 `sender.delayed.size`(지연 큐 크기), 합계 500건 초과 시 알림 (← REQ-OPS-06)
- 월 운영비 기준은 LLM 월 예산 상한(REQ-PRE-08)과 함께 정한다. 서버 비용은 0 (← REQ-NFR-05, OQ-21)
- REQ-OPS-10(알림 경로), REQ-OPS-12(배치 실행)는 OQ-20 확정 후 수정

## Deviation Log
> 작업 중 계획을 벗어난 지점을 기록한다.
- 2026-11-05: 첫 PR 리뷰(logic 사용자 결정 필요 9, spec 수정 필요 6, security 사용자 결정 필요 7/높음 2)에서 결정 K1~K4와 문서 보완이 추가됐다. ADR-0004 영향에 REQ-OPS-14, REQ-OPS-17, ADR-0005 영향에 REQ-OPS-15, REQ-SND-06이 더해졌다
- 2026-11-05: 레포 구조 검토에서 사용자가 Redis는 persistence, Kafka는 새 messaging 계층, ArchUnit은 architecture-test 모듈로 정했다(ADR-0006). F6 개인 봇은 미루지 않고 유지(검토 후 C안). `boundaries.conf`를 바꾸게 되어 REQ-ARCH-03, 05, 07, 09, REQ-TEST-04, 05, 06이 더해졌다
- 2026-11-05: 세 번째 리뷰(logic 수정 필요 2, spec 수정 필요 3)의 문구 누락을 반영하고, 사용자 결정으로 추가 리뷰 없이 머지한다
