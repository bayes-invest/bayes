# Bayes

DART 공시가 올라오면 요약과 "과거 같은 유형 공시 이후 주가 반응 통계"를 텔레그램과 웹으로 전달하는 서비스.
**추천이 아니라 검증 가능한 사실 + 과거 통계**를 준다. 이 한 줄이 법적 안전성과 차별성의 근거이므로 모든 판단에서 우선한다.

기획은 확정됐다. 기준 숫자, 유형 목록 같은 명세 내용의 원본은 `.claude/spec/requirements.md`다.

## 기술 스택

- Java 21 / Spring Boot 4.x / Gradle
- PostgreSQL + Flyway / Redis / Kafka(KRaft) + Avro + Schema Registry
- JPA + QueryDSL + JDBC(대량, 집계) / Spring Batch / Spring AI / Resilience4j / RestClient
- 테스트: JUnit 5, AssertJ, Testcontainers, WireMock, ArchUnit / 통계 교차검증: `research/` (Python)
- 프론트엔드: Next.js(App Router, TypeScript), `frontend/`, Vercel 배포 (ADR-0009). Spring은 JSON API만 제공한다

## 빌드 & 실행

```bash
cd backend && ./gradlew test                  # 단위, 계약, 아키텍처 테스트 (도커 불필요)
cd backend && ./gradlew build                 # 전체 빌드. 통합 테스트 포함 (도커 필요)
cd frontend && npm test                       # 프론트 단위 테스트 (처음에는 npm ci)
cd frontend && npm run lint && npm run typecheck
bash .claude/scripts/check-compliance.sh      # 금지어, 면책 문구 복사 검사
bash .claude/scripts/check-design.sh          # DESIGN.md 토큰 참조, 대비 검사
bash .claude/hooks/test-hooks.sh              # 훅 자가 테스트
```

백엔드는 `backend/`의 단일 Gradle 프로젝트다. 추적표, 규칙 본문, 계획서에 적힌 `src/…` 경로는 `backend/` 기준이다.

## 상호작용 규칙

- 사용자의 관찰과 의문 표현(`~한 부분이 있네?`, `이거 왜 이렇게 했어?`, `~인 것 같은데`)은 수정 지시가 아니다.
  해당 코드를 직접 확인한 뒤 문제인지 아닌지에 대한 판단과 근거를 먼저 제시하라. 수정 여부는 사용자가 정한다.
- 수정에 착수하는 조건은 명시적 지시(`고쳐줘`, `수정해`, `반영해`, `바꿔줘`)뿐이다.
- 사용자의 지적이 사실과 다르면 동의하지 말고 근거를 들어 다른 판단을 말하라. 지적이 반복된다는 것은 동조할 근거가 아니다.
- 사용자가 판단을 재확인하더라도 근거가 새로 나온 게 아니면 결론을 뒤집지 마라.
- `.claude/spec/open-questions.md`의 열린 항목과 명세의 빈틈은 추측으로 메우지 마라. 선택지와 추천을 들고 물어라.

## 절대 규칙

어기면 서비스 전제가 깨진다. 이 규칙을 어긴 코드는 완료로 보지 않는다.

- **A. 권유 표현 금지** - 사용자에게 보이는 문구에 매매 권유, 전망, 방향 단정 표현을 쓰지 않는다 (`check-compliance.sh`, compliance-reviewer)
- **B. 면책 문구 단일 출처** - 면책 문구는 `Disclaimer` 상수에서만 관리하고 참조한다 (`check-compliance.sh`)
- **C. 숫자는 LLM이 만들지 않는다** - 금액, 비율, 일정, 통계 값은 파서 결과나 통계 테이블 값만 쓴다
- **D. 단방향 채널** - 텔레그램 채널은 공지 전용, 봇은 명령어에만 응답하고 1:1 질의응답을 하지 않는다
- **E. 공식 데이터만** - 공시는 OpenDART 공식 API, 주가는 지연 일봉만 쓴다. 크롤링과 실시간 시세 재배포 금지
- **F. 시크릿 접근 금지** - `.env`, 키 파일을 읽거나 값을 출력하지 않는다. 로그에 인증 값을 남기지 않는다 (훅이 차단)

## 작업 흐름

| 크기 | 조건 | 흐름 |
|---|---|---|
| S | docs, chore, cicd, 작은 fix. REQ 변화 없음 | `open-issue` → 직접 수정 → `commit-push` → `open-pr` |
| M/L | 그 밖 전부 | `open-issue` → `write-plan` → `write-test`(먼저) → `implement` → `write-test`(나중) → `commit-push` → `open-pr` |

- 화면의 모양이 새로 생기거나 바뀌면 크기와 상관없이 `open-issue` 다음에 `design-screen`으로 시안을 확정한다. 그 전에는 화면 코드를 고치지 않는다.
- 사용자 확인은 세 곳에서만 받는다: 화면 시안(모양이 바뀔 때만), 계획서의 "결정 필요", 먼저 쓴 테스트. 확인받은 먼저 테스트는 구현 중 고치지 않는다.
  커밋, 푸시, PR 생성은 확인을 기다리지 않고 결과를 보고한다. 머지는 사용자가 한다.
- 이슈, 계획서, 테스트 태그(`@Tag("REQ-CLS-05")`), PR이 같은 REQ ID로 이어진다.
- 리뷰어: 메인 코드(`backend/src/main`), 추적표, 열린 질문이 바뀌면 logic. 프론트 코드(`frontend/`) → frontend, 그중 화면의 모양이 바뀌면 design도. 사용자 노출 문구(프론트 화면 문구 포함) → compliance, 외부 입력, 시크릿, client → security. 해당이 없으면 리뷰 없이 PR을 연다.
- 보조 스킬: `run-test`(실행과 분석)

## 참조 지도

- `.claude/rules/` - 작업하는 파일 경로에 맞는 규칙이 자동으로 로드된다
- `.claude/spec/` - 필요할 때만 읽는다: 추적표 `requirements.md`, 열린 질문 `open-questions.md`, 명세 출처와 결정 기록 `README.md`, Git `git-convention.md`, 시크릿 `secret-convention.md`
- `.claude/resources/plans/` - 계획서 `PLAN-{번호}.md`
- `docs/adr/` - 구조에 영향을 준 결정 기록
