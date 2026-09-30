---
description: 기능 모듈 내부 구조, 트랜잭션, 모듈 간 이벤트 규칙
paths:
  - "modules/**/src/main/java/**/*.java"
---

# Module

## 패키지

```
com.bayes.{모듈}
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
- **외부 호출(DART, KIS, LLM, 텔레그램)을 DB 트랜잭션 안에 두지 않는다.** 외부 호출 → 결과를 짧은 트랜잭션으로 저장
- **커밋 전 데이터를 다음 단계로 넘기지 않는다.** 모듈 간 이벤트는 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`로 받는다
- 다음 단계를 비동기로 돌릴지, 실패 건을 어떻게 되살릴지는 OQ-06
