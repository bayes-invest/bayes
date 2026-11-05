# Bayes

DART 공시가 올라오면 요약과 "과거 같은 유형 공시 이후 주가 반응 통계"를 텔레그램과 웹으로 전달하는 서비스.
**추천이 아니라 검증 가능한 사실 + 과거 통계**를 준다. 이 한 줄이 법적 안전성과 차별성의 근거이므로 모든 판단에서 우선한다.

기획서와 기능 명세서는 아직 확정 전이다. 명세 내용(기준 숫자, 유형 목록, 모듈 구성)은 이 파일이 아니라 `.claude/spec/requirements.md`에 있다.

## 기술 스택

- Java / Spring Boot / Gradle 멀티모듈 - 버전은 `gradle/libs.versions.toml` (Spring Boot 버전은 OQ-01)
- PostgreSQL + Flyway / Redis / Kafka(KRaft) + Avro + Schema Registry
- JPA(상태 데이터) + QueryDSL(OpenFeign 포크, JPA 조회) + JDBC(대량, 집계)
- Spring Batch / Spring AI / Resilience4j / RestClient
- 테스트: JUnit 5, AssertJ, Testcontainers, WireMock, ArchUnit / 통계 교차검증: `research/` (Python)
- 포맷: Spotless + Eclipse 포맷터

## 빌드 & 실행

골격 이슈에서 채운다. 확정 전까지 에이전트가 쓸 수 있는 검사:

```bash
harness/scripts/verify-fast.sh      # 금지어, 면책, 모듈 경계, 요구사항 추적, 문서-코드 정합, 테스트 잠금, 강제 수단
bash .claude/hooks/test-hooks.sh    # 훅 자가 테스트
```

## 상호작용 규칙

- 사용자의 관찰과 의문 표현(`~한 부분이 있네?`, `이거 왜 이렇게 했어?`, `~인 것 같은데`)은 수정 지시가 아니다.
  해당 코드를 직접 확인한 뒤 문제인지 아닌지에 대한 판단과 근거를 먼저 제시하라. 수정 여부는 사용자가 정한다.
- 수정에 착수하는 조건은 명시적 지시(`고쳐줘`, `수정해`, `반영해`, `바꿔줘`)뿐이다.
- 사용자의 지적이 사실과 다르면 동의하지 말고 근거를 들어 다른 판단을 말하라. 지적이 반복된다는 것은 동조할 근거가 아니다.
- 사용자가 판단을 재확인하더라도 근거가 새로 나온 게 아니면 결론을 뒤집지 마라.
- 리뷰와 지적은 질문형으로 쓰고, 근거 한 줄과 고친 모습의 코드 예시를 붙여라.
- `.claude/spec/open-questions.md`의 열린 항목과 명세의 빈틈은 추측으로 메우지 마라. 선택지와 추천을 들고 사용자에게 물어라.

## 절대 규칙

어기면 서비스 전제가 깨진다. 이 규칙을 어긴 코드는 완료로 보지 않는다.
괄호 안의 `강제`는 지금 동작하는 장치, `예정`은 아직 없는 장치다. **예정만 있는 규칙은 막아 주는 것이 없으니 직접 지켜라.**

- **A. 권유 표현 금지** - 사용자에게 보이는 문구에 매매 권유, 전망, 방향 단정 표현을 쓰지 않는다
  (강제: `forbidden-words.txt`, `check-compliance.sh`, 편집 직후 검사, compliance-reviewer)
- **B. 면책 문구 단일 출처** - 면책 문구는 `Disclaimer` 상수에서만 관리하고 참조한다. 문장을 복사해 쓰지 않는다
  (강제: `check-compliance.sh`)
- **C. 숫자는 LLM이 만들지 않는다** - 금액, 비율, 일정, 통계 값은 파서 결과나 통계 테이블 값만 쓴다
  (강제: compliance-reviewer / 예정: 요약 검증기 테스트)
- **D. 단방향 채널** - 텔레그램 채널은 공지 전용, 봇은 명령어에만 응답하고 1:1 질의응답을 하지 않는다
  (강제: compliance-reviewer / 예정: 봇 명령 테스트)
- **E. 공식 데이터만** - 공시는 OpenDART 공식 API, 주가는 지연 일봉만 쓴다. 크롤링과 실시간 시세 재배포 금지
  (강제: spec-reviewer, security-reviewer)
- **F. 시크릿 접근 금지** - `.env`, 키 파일을 읽거나 값을 출력하지 않는다. 로그에 인증 값을 남기지 않는다
  (강제: 권한 deny, `pre-file.sh`, `pre-bash.sh` / 예정: client 마스킹 테스트)

예정 장치가 생기면 `harness/scripts/check-enforcement.sh`에 한 줄을 넣고 여기 표기를 `강제`로 바꾼다.

## 작업 흐름

작업 크기는 `open-issue`가 제안하고 사용자가 확정한다. 이슈 본문과 계획서에 `크기: S|M|L`로 남는다.

| 크기 | 조건 | 흐름 | 리뷰어 |
|---|---|---|---|
| S | docs, chore, cicd, 한 파일 안의 fix. REQ 변화 없음 | (이슈) → 직접 수정 → `commit-push` → `open-pr` | logic |
| M | REQ 1~2개, 모듈 1개, 스키마와 모듈 간 이벤트 변경 없음, 열린 질문 안 걸림 | `open-issue` → `write-plan`(간이) → `write-test`(먼저) → **잠금** → `implement` → `write-test`(나중) → `commit-push` → `open-pr` | logic, spec + 해당 |
| L | 그 밖 전부 | M과 같고 `write-plan`(전체) | logic, spec + 해당 |

- 애매하면 한 단계 큰 쪽으로 정한다. 작업 중 크기를 넘어서면 멈추고 사용자에게 알린다.
- 사람이 보는 게이트는 두 곳이다: **계획서**("결정 필요"가 남아 있으면 다음으로 가지 않는다)와 **먼저 쓴 테스트 잠금**.
- 먼저 쓴 테스트는 구현의 정답이다. 사용자가 확인한 뒤 `harness/scripts/lock-tests.sh`로 잠그고, 잠긴 테스트는 고치지 않는다.
- 이슈, 계획서, 테스트 태그(`@Tag("REQ-CLS-05")`), PR이 같은 REQ ID로 이어진다.
- 해당 리뷰어: 사용자 노출 문구 → compliance, 통계, 배치, `research/` → stats, 외부 입력, 시크릿, client → security.
- 단계 사이에는 `/clear` 후 다음 스킬을 부른다. 인계는 계획서의 `진행:` 줄이 맡는다. 세션을 열면 훅이 위치를 알려준다.
- 스킬의 `model`, `effort` 지정은 사용자가 답하면 풀린다. 계획, 명세 동기화처럼 대화가 이어지는 작업은 세션 모델을 올려 두고 시작한다.
- 보조 스킬: `run-test`(실행과 분석), `sync-spec`(명세 → 추적표), `golden-case`(골든 케이스), `gate-check`(게이트 판정)

## 참조 지도

- `.claude/rules/` - 작업하는 파일 경로에 맞는 규칙이 자동으로 로드된다
- `.claude/spec/` - 필요할 때만 읽는다: 추적표(SSOT) `requirements.md`, 열린 질문 `open-questions.md`,
  원본 문서와 동기화 `README.md`, Git `git-convention.md`, 시크릿 `secret-convention.md`
- `.claude/resources/` - 작업 산출물: `plans/PLAN-{번호}.md`(+ 잠금 `.lock`), `gates/gate-{번호}-{날짜}.md`
- `docs/adr/` - 구조에 영향을 준 결정 기록
- `harness/` - 센서 스크립트, 모듈 경계 설정, 설치 안내, 도입 기준
