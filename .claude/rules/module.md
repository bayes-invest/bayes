---
description: 기능 모듈 내부 구조, 트랜잭션, 모듈 간 이벤트 규칙
paths:
  - "backend/src/main/java/bayes/module/collector/**"
  - "backend/src/main/java/bayes/module/classifier/**"
  - "backend/src/main/java/bayes/module/stats/**"
  - "backend/src/main/java/bayes/module/summary/**"
  - "backend/src/main/java/bayes/module/notifier/**"
  - "backend/src/main/java/bayes/module/sender/**"
  - "backend/src/main/java/bayes/module/web/**"
---

# Module

## 패키지

```
bayes.module.{모듈}
├── service/     # {도메인}QueryService, {도메인}CommandService
├── scheduler/   # @Scheduled 진입점: 주기 판단 + service 호출만
├── listener/    # 다른 모듈 이벤트 진입점: service 호출만
├── dto/         # 모듈 내부 전달용 record
└── config/      # @ConfigurationProperties, 모듈 설정
```

- 스케줄러와 리스너에는 비즈니스 로직을 두지 않는다. 판단, 트랜잭션, 저장은 서비스에서
- Facade를 두지 않는다. 모듈 사이의 조합은 이벤트가 맡는다. 모듈 안에서 서비스 둘을 조합할 일이 생기면 그때 논의한다
- 다른 모듈의 클래스를 참조하지 않는다. 필요한 것은 domain 포트나 이벤트로 받는다
- 모듈 간 이벤트 record는 이 모듈 안에 두지 않는다 (OQ-08)

## 트랜잭션

- `@Transactional`은 서비스 메서드에만 붙인다. 조회는 `@Transactional(readOnly = true)`. 스케줄러와 리스너에는 붙이지 않는다
- **외부 호출(DART, 공공데이터포털, LLM, 텔레그램)을 DB 트랜잭션 안에 두지 않는다.** 외부 호출 → 결과를 짧은 트랜잭션으로 저장
- **커밋 전 데이터를 다음 단계로 넘기지 않는다.** 모듈 간 이벤트는 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`로 받는다
- 받는 쪽은 `@Async` + `@TransactionalEventListener(phase = AFTER_COMMIT)`. 리스너는 서비스 호출만 한다 (ADR-0003)
- **이벤트 발행은 트랜잭션 안에서 한다.** 트랜잭션 밖에서 발행하면 `AFTER_COMMIT` 리스너가 호출되지 않는다. `fallbackExecution`을 켜지 않는다 (ADR-0003)
- 이벤트 record는 `bayes.domain.event`에 두고 식별자만 담는다. 받는 쪽이 저장소에서 다시 읽는다 (ADR-0003)
- **리스너는 멱등이어야 한다.** 복구 스케줄러가 같은 이벤트를 다시 보낼 수 있다. 서비스는 처리 단계를 먼저 확인하고, 이미 지난 단계면 아무것도 하지 않는다 (ADR-0003)
