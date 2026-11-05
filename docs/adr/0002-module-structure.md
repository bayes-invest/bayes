# 0002. 모듈 구성: persistence 신설, 마이그레이션 위치, 루트 패키지

- 상태: 일부 대체됨(→ 0007): 루트 패키지 규약
- 날짜: 2026-10-02
- 관련: OQ-03, OQ-04, OQ-09, #4

## 맥락
명세 초안은 저장소 포트와 구현의 위치를 정하지 않았고, 마이그레이션을 domain에 두었다.
domain이 Spring Data와 JDBC를 알면 순수성 규칙이 깨지고, 모듈마다 저장소 구현이 흩어진다.
ArchUnit 규칙과 `harness/boundaries.conf`는 패키지 이름에 의존하므로 루트 패키지 규약이 먼저 정해져야 한다.

## 결정
- 저장소 포트는 domain의 `port/`, 구현(Spring Data, QueryDSL, JDBC)은 새 `persistence` 모듈에 둔다. persistence는 domain, common만 참조한다
- Flyway 마이그레이션은 `persistence/src/main/resources/db/migration/`에 둔다
- 루트 패키지는 `com.bayes.{common | domain | persistence | client.<이름> | <모듈이름> | app.<이름>}`. 예: `com.bayes.client.dart`, `com.bayes.collector`, `com.bayes.app.server`

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| persistence 모듈 신설 | domain 순수성 유지, 저장소 구현과 SQL이 한곳에 모인다 | 모듈 하나가 늘어난다 | 채택 |
| 기능 모듈마다 저장소 구현 | 기능별 응집 | 모듈이 Spring Data를 알게 되고, 같은 테이블을 여러 모듈이 각자 다룬다 | 기각 |
| domain에 구현 포함 | 모듈 수 최소 | domain이 Spring Data, JDBC에 의존 | 기각 |
| 패키지에 계층 접두 포함 (`com.bayes.module.collector`) | ArchUnit 패턴이 단순 | 패키지 경로가 길어지고 모듈 디렉터리 이름과 어긋난다 | 기각 |

## 영향
- 레포 구조와 의존 허용표에 persistence 추가 (명세 §3, §4.2)
- `harness/boundaries.conf`의 persistence 줄, `ArchitectureTest`의 패키지 패턴이 이 규약을 따른다
- 규칙 파일 `persistence.md`, `migration.md`의 위치 표기가 확정된다
