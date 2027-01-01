# Bayes

공시는 사실을, 과거는 맥락을. Bayes가 둘을 함께 전합니다.

DART 공시가 올라오면 공시 내용과 과거 같은 유형 공시 이후의 주가 반응 통계를 함께 보여주는 서비스를 만들고 있습니다.
공시가 낯선 개인 투자자가 사실과 통계를 오해 없이 읽도록 돕는 것이 목표입니다.

> 종목 추천이나 매매 권유를 하지 않습니다. 확인할 수 있는 사실과 과거 통계만 다룹니다.

## 진행 상황

| 기능 | 상태 |
|---|---|
| 공시 수집과 유형 분류 | 구현 |
| 시세 적재, 공시 유형별 통계 배치 | 구현 |
| Python 독립 교차검증 | 완료 |
| 오늘의 공시 목록 화면, 휴장일 안내 | 구현 |
| 공시 상세와 통계 표시 화면 | 예정 |
| 공시 요약, 텔레그램 발송 | 예정 |

아직 정식 배포 전입니다. 통계는 계산과 검증까지 끝났고, 화면에는 공시 목록만 보입니다.

## 구조

```mermaid
flowchart LR
  DART[OpenDART 공시] --> SERVER[app-server<br/>수집, 분류, 조회 API]
  DART -->|과거 공시| BATCH
  DATA[공공데이터포털<br/>시세, 지수, 휴장일] --> BATCH[app-batch<br/>적재, 분류, 통계]
  SERVER <--> DB[(PostgreSQL)]
  BATCH <--> DB
  SERVER <--> REDIS[(Redis)]
  BATCH <--> REDIS
  WEB[Next.js 웹] --> SERVER
  DB -.->|CSV| PY[Python 교차검증]
```

- `backend/` - Spring Boot 서버와 배치 (Java 21, 단일 Gradle 프로젝트)
- `frontend/` - Next.js 웹 화면 (TypeScript, Node 24)
- `research/` - 통계 교차검증 (Python, Gradle 빌드 밖)
- `docs/` - 제품 맥락(`PRODUCT.md`), 디자인 기준(`DESIGN.md`), 확정 시안(`design/`), 구조에 영향을 준 결정 기록(`adr/`)
- `.claude/` - 개발 하네스 (규칙, 스킬, 훅, 요구사항 추적표)

## 설계에서 신경 쓴 점

- **공시를 빠뜨리거나 두 번 처리하지 않기**: DB에 새로 저장된 공시만 이벤트를 내고, Redis의 확인 표시는 저장 뒤에 남깁니다. 피크 시간에는 당일 목록을 주기적으로 끝까지 다시 읽습니다.
- **생존 편향 막기**: 상장폐지된 회사의 공시도 통계에 들어가도록 과거 데이터를 적재합니다.
- **통계를 독립적으로 검증하기**: Java 구현을 보지 않고 요구사항만으로 Python에서 다시 계산해, 유형, 시장, 기간별 평균 84개가 모두 일치하는 것을 확인했습니다. ([결과](research/stats/RESULT.md))
- **규칙을 자동으로 검사하기**: 패키지 의존 방향은 ArchUnit으로, 투자 권유 표현은 금지어 검사로 확인합니다.

구조에 영향을 준 결정과 기각한 대안은 [결정 기록](docs/adr/README.md)에 있습니다.

## 기술 스택

| 분류 | 기술 |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Batch, JDBC, Resilience4j, ShedLock |
| Database | PostgreSQL, Redis, Flyway |
| Frontend | Next.js, TypeScript |
| Test | JUnit 5, Testcontainers, WireMock, ArchUnit |

## 실행

```bash
cd backend && ./gradlew test        # 단위, 계약, 아키텍처 테스트 (도커 불필요)
cd backend && ./gradlew build       # 전체 빌드. 통합 테스트 포함 (도커 필요)

cd frontend && npm ci             # 처음 한 번
cd frontend && npm run dev        # 개발 서버. /api/*는 BACKEND_URL(기본 http://localhost:8080)로 넘긴다
cd frontend && npm test           # 프론트 단위 테스트
```

## 데이터 출처

- 공시: OpenDART
- 시세, 지수: 공공데이터포털 금융위원회 주식시세정보, 지수시세정보

광고와 유료 기능이 없는 비상업 프로젝트입니다.
