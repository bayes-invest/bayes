# 결정 기록 (ADR)

구조에 영향을 준 결정을 남긴다. 기준: **되돌리려면 여러 모듈을 고쳐야 하는가.**
그렇지 않은 작은 결정은 `.claude/spec/open-questions.md`의 해당 항목 안에서 닫는다.

- 파일명: `NNNN-{kebab-case-제목}.md`, 템플릿: `0000-template.md`
- 열린 질문을 해결한 결정이면 해당 OQ 상태를 `해결(ADR-NNNN)`로 바꾼다
- 결정을 뒤집을 때는 기존 파일을 고치지 않고 새 ADR을 쓰고, 옛 ADR 상태를 `대체됨(→ NNNN)`으로 바꾼다

## 목록

| 번호 | 제목 | 상태 |
|---|---|---|
| [0001](0001-spring-boot-4.md) | Spring Boot 4.x 채택 | 채택 |
| [0002](0002-module-structure.md) | 모듈 구성: persistence 신설, 마이그레이션 위치, 루트 패키지 | 일부 대체됨(→ 0007) |
| [0003](0003-async-events-and-recovery.md) | 모듈 간 이벤트의 비동기 처리와 복구 경로 | 채택 |
| [0004](0004-deploy-club-server.md) | 배포 환경: 동아리 공용 서버 | 채택 |
| [0005](0005-sender-process-and-kafka.md) | 발송기 분리와 Kafka 발송 큐 | 일부 대체됨(→ 0007) |
| [0006](0006-module-layout-messaging-redis.md) | 모듈 구성 확장: messaging 계층, Redis 위치, 아키텍처 테스트 모듈 | 일부 대체됨(→ 0007) |
| [0007](0007-single-gradle-project.md) | 단일 Gradle 프로젝트와 패키지 계층 | 채택 |
| [0008](0008-non-commercial-krx-data.md) | 비상업 운영과 KRX Open API 가격 출처 | 일부 대체됨(→ 0010) |
| [0009](0009-nextjs-frontend.md) | Next.js 프론트엔드와 Vercel 배포 | 채택 |
| [0010](0010-public-data-price-source.md) | 공공데이터포털 가격 출처 | 채택 |
