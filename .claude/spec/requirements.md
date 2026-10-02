---
description: Bayes 요구사항 추적표(SSOT). 요구사항마다 ID, 출처, 검증 방법, 상태를 둔다
---

# 요구사항 추적표

> 기준 문서: 기획서 2026-09-22T06:11Z, 명세서 2026-10-02T08:13Z (sync-spec 2026-10-02)
> 단계: 확정 전 - 원본은 Notion, 이 표는 `sync-spec`이 갱신한다

## 작성 규칙

### 칸

| 칸 | 내용 |
|---|---|
| ID | `REQ-{영역}-{순번}` |
| 요구사항 | 지켜야 할 조건 하나를 한 줄로. 기준 숫자는 그대로 적는다 |
| 출처 | 원문의 위치 (`기획 §4`, `명세 §6.3`). 애매하면 이 절로 돌아간다 |
| 검증 방법 | `단위` / `골든` / `계약` / `저장소` / `통합` / `배치` / `아키텍처` / `교차검증` / `수동` / `게이트` |
| 상태 | `TODO` / `WIP` / `DONE` / `재검토` / `폐기` |

### ID

- 영역 약어 + 영역 안 순번. 순번은 두 자리부터 (`REQ-CLS-05`)
- 번호는 재사용하지 않는다. 요구사항을 없애면 행을 지우지 않고 상태를 `폐기`로 바꾼다
- 기준만 바뀌고 의미가 같으면 같은 ID를 유지한다 (표본 하한 30 → 50)
- 의미가 달라지면 새 ID를 받고, 옛 행은 `폐기`로 두고 요구사항 칸 끝에 `→ REQ-…`를 적는다

### 상태

| 상태 | 뜻 | 바꾸는 주체 |
|---|---|---|
| TODO | 아직 구현 전 | `sync-spec` (신규 행) |
| WIP | 구현됨, 검증 전 | `implement` |
| DONE | 검증 방법대로 확인됨 (테스트면 REQ 태그가 붙은 테스트 통과) | `write-test`, 수동과 게이트는 사용자 |
| 재검토 | 명세가 바뀌어 기존 구현과 테스트가 옛 기준일 수 있음 | `sync-spec` |
| 폐기 | 더 이상 요구하지 않음. 행은 남긴다 | `sync-spec` |

### 영역

| 약어 | 영역 | 약어 | 영역 |
|---|---|---|---|
| COL | 공시 수집 | LEGAL | 법적 전제 |
| CLS | 공시 분류 | DATA | 데이터 전제 |
| STAT | 통계 | ARCH | 모듈 구조, 의존 방향, 패키지 |
| SUM | 요약 | DB | 스키마 |
| SND | 발송 | NFR | 비기능 |
| BOT | 개인 봇 | OPS | 운영 |
| WEB | 웹 | TEST | 테스트 전략 |
| DIS | 면책 | CI | CI, 배포 |
| PRE | 착수 전 확인 | GATE | 현실성 점검 게이트 |
| BASE | 골격 공통 기반 (의존성 주입, 예외, 이벤트, 설정, 로깅) | | |

영역이 더 필요하면 이 표에 먼저 추가한다.

### 다른 파일과의 연결

- 테스트는 `@Tag("REQ-…")`로, 상수는 `// REQ-…` 주석으로 이 표의 ID를 가리킨다
- 열린 질문에 걸린 요구사항은 요구사항 칸 끝에 `(OQ-xx)`를 붙인다
- 모듈 경계 검사(`harness/boundaries.conf`)와 규칙 파일은 ARCH 영역을 따른다

---

## 요구사항

출처 표기: `기획 §N`은 서비스 기획서, `명세 §N`은 기능 명세서 v2의 절 번호. 충돌 결정은 `.claude/spec/README.md`의 충돌 결정 표.

### LEGAL 법적 전제

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-LEGAL-01 | 종목 추천, 매매 시점 안내를 하지 않고 공시 사실과 과거 통계만 제공한다 | 기획 §1, §2 | 수동 | TODO |
| REQ-LEGAL-02 | 텔레그램 채널은 단방향(운영자만 발신)으로 운영하고 토론 그룹(댓글)을 연결하지 않는다 | 기획 §2, 명세 §13.4 | 수동 | TODO |
| REQ-LEGAL-03 | 유료 양방향 채팅방을 만들지 않는다 | 기획 §2 | 수동 | TODO |
| REQ-LEGAL-04 | 범위 밖: 자동매매, 종목 추천, 실시간 시세 표시, 모바일 앱, 유료 리딩 | 기획 §2 | 수동 | TODO |
| REQ-LEGAL-05 | 유료 티어 오픈 전 유사투자자문업 신고 필요 여부를 전문가에게 확인한다 | 기획 §8, §10 | 게이트 | TODO |

### DATA 데이터 전제

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-DATA-01 | 공시는 OpenDART 공식 API로만 수집한다. 웹 크롤링 금지 | 기획 §2, §5 | 수동 | TODO |
| REQ-DATA-02 | 주가는 지연 일봉만 사용한다. 실시간 시세를 받거나 재배포하지 않는다 | 기획 §2 | 수동 | TODO |
| REQ-DATA-03 | 가격은 KIS 수정주가만 쓰고 원주가와 섞지 않는다 | 명세 §9 | 배치 | TODO |
| REQ-DATA-04 | 과거 공시 5년치와 일봉, 지수로 유형별 통계를 만든다 | 기획 §2, 명세 §8.6, §9 | 배치 | TODO |
| REQ-DATA-05 | 상장폐지 종목의 시세를 받지 못하면 해당 공시를 제외 사유 `NO_PRICE`로 기록한다 (충돌 결정) | 명세 §9 | 배치 | TODO |
| REQ-DATA-06 | KRX 공식 경로로 상장폐지 종목 시세를 보완할 수 있는지 게이트 1에서 확인한다. 크롤링은 쓰지 않는다 | 명세 §9, 충돌 결정 | 게이트 | TODO |
| REQ-DATA-07 | 거래일 캘린더는 코스피 지수 일봉이 존재하는 날짜로 만들고 과거 날짜에만 쓴다 | 명세 §9 | 단위 | TODO |
| REQ-DATA-08 | 상장주식수는 일봉에 넣지 않고 `stock_master`의 현재 값만 둔다 | 명세 §9 | 저장소 | TODO |

### ARCH 모듈 구조, 의존 방향, 패키지

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-ARCH-01 | 하나의 모노레포, Gradle 멀티모듈. 배포 단위는 app-server(상시), app-batch(cron) 두 bootJar (충돌 결정) | 명세 §3 | 수동 | TODO |
| REQ-ARCH-02 | `research/`는 Gradle 빌드에 포함하지 않는다 | 명세 §3 | 수동 | TODO |
| REQ-ARCH-03 | 의존은 apps → modules → domain ← persistence, clients 한 방향. 모두 common을 참조할 수 있다 | 명세 §4.2 | 아키텍처 | TODO |
| REQ-ARCH-04 | domain은 `jakarta.persistence`와 common만 참조한다. Spring Web, HTTP 클라이언트, Spring Data, JDBC 금지 (OQ-02) | 명세 §4.2 | 아키텍처 | TODO |
| REQ-ARCH-05 | module-\*은 clients, persistence, 다른 module을 참조하지 않는다 | 명세 §4.2 | 아키텍처 | TODO |
| REQ-ARCH-06 | client끼리 참조하지 않고, client와 persistence는 modules를 모른다 | 명세 §4.2 | 아키텍처 | TODO |
| REQ-ARCH-07 | common은 다른 bayes 모듈을 참조하지 않는다 | 명세 §4.2 | 아키텍처 | TODO |
| REQ-ARCH-08 | 루트 패키지는 `com.bayes` 아래 common, domain, persistence, `client.<이름>`, `<모듈이름>`, `app.<이름>` (ADR-0002) | 명세 §4.3 | 아키텍처 | TODO |
| REQ-ARCH-09 | 기능 모듈 내부는 service, scheduler, listener, dto, config 패키지. 스케줄러와 리스너에는 비즈니스 로직을 두지 않는다 | 명세 §4.3 | 수동 | TODO |
| REQ-ARCH-10 | module-\*의 빌드 파일에 client, persistence 의존을 넣지 않는다 | 명세 §4.4 | 아키텍처 | TODO |
| REQ-ARCH-11 | ArchUnit 규칙은 일부러 위반하는 클래스로 실제 실패하는지 확인한다. 모듈이 생기면 `allowEmptyShould`를 지운다 | 명세 §4.4 | 아키텍처 | TODO |
| REQ-ARCH-12 | 인자 없는 `now()`를 부르지 않고 주입한 `Clock`으로만 시각을 얻는다 | 명세 §7.1 | 아키텍처 | TODO |
| REQ-ARCH-13 | Spring Boot 4.x 최신 부 버전, 버전은 `libs.versions.toml` 한 곳에서 고정 (ADR-0001) | 명세 §4.1 | 수동 | TODO |

### BASE 골격 공통 기반 (의존성 주입, 예외, 이벤트, 설정, 로깅)

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-BASE-01 | 생성자 주입만 쓴다. 필드 주입, 세터 주입, `@Autowired` 금지 | 명세 §5.1 | 수동 | TODO |
| REQ-BASE-02 | 순환 의존을 허용하지 않는다(`allow-circular-references=false`). `@Lazy`로 풀지 않는다 | 명세 §5.1 | 통합 | TODO |
| REQ-BASE-03 | `@Profile`, `@ConditionalOnProperty`는 client 구현 선택에만 쓴다 | 명세 §5.1 | 수동 | TODO |
| REQ-BASE-04 | 기능 모듈은 앱의 `scanBasePackages`로, persistence와 client는 앱이 `@Import`로 명시해 등록한다 | 명세 §5.2 | 통합 | TODO |
| REQ-BASE-05 | `RestClient`는 빈으로 노출하지 않고 client 설정 안에서 만들어 포트 구현에 넘긴다 | 명세 §5.2 | 수동 | TODO |
| REQ-BASE-06 | `@EnableScheduling`은 app-server에만 둔다. app-batch에서 폴링 스케줄러가 돌지 않는다 | 명세 §5.2 | 통합 | TODO |
| REQ-BASE-07 | 상세 파서가 빠진 분류 유형이 있으면 앱 기동이 실패한다 | 명세 §5.3 | 단위 | TODO |
| REQ-BASE-08 | `Clock` 빈은 하나, 기준 시간대는 Asia/Seoul | 명세 §5.4 | 단위 | TODO |
| REQ-BASE-09 | 공통 예외는 `BayesException(ErrorCode)`. `ErrorCode`는 코드와 내부용 메시지만 가진다 | 명세 §6.1 | 단위 | TODO |
| REQ-BASE-10 | 외부 오류는 client가 `ExternalSourceException(source, retryable, retryAfter)`로 바꾼다. 매핑은 명세 §6.2 표 | 명세 §6.2 | 계약 | TODO |
| REQ-BASE-11 | 재시도는 client 계층에서만 건다(지수 백오프 2, 4, 8초, 설정값). 서비스는 재시도하지 않는다 | 명세 §6.2 | 계약 | TODO |
| REQ-BASE-12 | 실패를 결과값으로 돌려주는 곳은 분류 파서와 요약 검증기 두 곳뿐이다 | 명세 §6 | 단위 | TODO |
| REQ-BASE-13 | 예외는 경계 처리기에서 한 번만 ERROR로 기록한다. `catch (Exception e)`는 경계에서만 | 명세 §6 | 수동 | TODO |
| REQ-BASE-14 | 웹: `*_NOT_FOUND`와 경로 변수 형식 오류는 404 템플릿, 그 외는 500 템플릿. 응답에 스택트레이스가 없다 | 명세 §6.3, §6.6 | 통합 | TODO |
| REQ-BASE-15 | `/api/**` 오류는 `ProblemDetail`에 `code` 속성을 담는다 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-16 | ErrorCode → HTTP 상태 매핑은 module-web 한 곳: NOT_FOUND 계열 404, EXTERNAL_\* 503, 그 외 500 | 명세 §6.3 | 단위 | TODO |
| REQ-BASE-17 | 비동기 리스너의 예외는 `EventFailureHandler`가 rceptNo와 함께 기록하고 `pipeline.failures{stage}`를 올린다 | 명세 §6.3, §6.6 | 통합 | TODO |
| REQ-BASE-18 | `@Scheduled` 예외는 기록 후 스케줄을 유지한다. 인증 실패(EXT-001)는 즉시 관리자 알림 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-19 | 설정은 `@Validated` `@ConfigurationProperties` record. 필수 키가 없거나 값이 틀리면 기동이 실패한다 | 명세 §6.3, §7.1 | 통합 | TODO |
| REQ-BASE-20 | 관리자 알림(`AdminAlert`) 실패는 예외로 올리지 않는다. 같은 제목은 10분에 한 번만 보낸다(설정값) | 명세 §6.5 | 단위 | TODO |
| REQ-BASE-21 | 모듈 간 이벤트 record는 `com.bayes.domain.event`에 두고 식별자만 담는다 (ADR-0003) | 명세 §7.2 | 아키텍처 | TODO |
| REQ-BASE-22 | 이벤트는 `@Async` + `AFTER_COMMIT`으로 받고, 발행은 트랜잭션 안에서 한다. `fallbackExecution` 금지 (ADR-0003) | 명세 §7.2 | 통합 | TODO |
| REQ-BASE-23 | 리스너는 멱등이다. 서비스가 처리 단계를 확인해 이미 지난 단계면 무동작, 동시 처리는 `@Version`으로 막는다 | 명세 §7.2 | 통합 | TODO |
| REQ-BASE-24 | 외부 호출(DART, KIS, LLM, 텔레그램)은 DB 트랜잭션 밖에서 하고 결과만 짧은 트랜잭션으로 저장한다 | 명세 §7.2 | 통합 | TODO |
| REQ-BASE-25 | 처리 단계는 COLLECTED, CLASSIFIED, SUMMARIZED, COMPLETED, FAILED, BACKFILLED. 허용 전이는 enum이 가지고 위반은 `ILLEGAL_STATE_TRANSITION` | 명세 §7.3 | 단위 | TODO |
| REQ-BASE-26 | 복구 스케줄러는 5분마다 정체 건을 단계에 맞는 이벤트로 재발행하고, 재시도 3회 초과 시 FAILED와 관리자 알림 (OQ-12) | 명세 §7.3 | 통합 | TODO |
| REQ-BASE-27 | BACKFILLED 공시는 복구 스케줄러와 요약, 발송 경로의 대상이 아니다 | 명세 §7.3 | 통합 | TODO |
| REQ-BASE-28 | 배포 없이 바꿀 값은 설정, 바뀌면 코드와 테스트도 바뀌는 명세 기준값은 `static final` 상수 + REQ 태그 | 명세 §7.1 | 수동 | TODO |
| REQ-BASE-29 | JSON 구조 로그에 traceId, rceptNo, module, event를 남기고, MDC를 비동기 실행기로 전달한다 | 명세 §7.4 | 통합 | TODO |
| REQ-BASE-30 | 로깅 인터셉터 하나가 DART `crtfc_key`(쿼리), 텔레그램 토큰(URL 경로), KIS 앱키, 시크릿, 접근 토큰(헤더)을 가린다 | 명세 §7.4 | 단위 | TODO |
| REQ-BASE-31 | 금액, 비율, 가격, 사용자에게 보이는 값은 `BigDecimal`, 통계 연산은 `double` | 명세 §7.1 | 수동 | TODO |

### COL 공시 수집

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-COL-01 | OpenDART `list.json`의 당일(KST) 목록을 `sort=date`, `sort_mth=desc`, `page_count=100`으로 읽는다 | 기획 §4 F1, 명세 §8 | 계약 | TODO |
| REQ-COL-02 | 주기: 평일 07:00～20:00 60초, 평일 그 외 10분, 토, 일 30분. 공휴일은 평일로 취급 | 명세 §8.2 | 단위 | TODO |
| REQ-COL-03 | `PollTrigger`가 직전 완료 시각 + 정책 간격으로 다음 실행을 정한다(시간대, 백오프 반영) | 명세 §8.2 | 단위 | TODO |
| REQ-COL-04 | corp_cls Y(코스피), K(코스닥)만 저장한다 | 명세 §8 | 단위 | TODO |
| REQ-COL-05 | 한 회차에 최대 5페이지까지 읽는다 | 명세 §8.1 | 단위 | TODO |
| REQ-COL-06 | 종료 판정은 상장 필터 전 전체 rcept_no 기준으로 한다. 비상장 행만 있는 페이지 뒤의 상장사 공시를 놓치지 않는다 | 명세 §8.1 | 단위 | TODO |
| REQ-COL-07 | 본 rcept_no는 Redis 집합(`collector:seen:{날짜}`, TTL 3일)으로 판정하고, Redis 장애 시 최대 페이지까지 읽는다 | 명세 §8.1 | 통합 | TODO |
| REQ-COL-08 | 페이지 전체가 본 것이면 종료한다. PRE-02 확인 전에는 연속 2페이지가 본 것일 때 종료 | 명세 §8.1 | 단위 | TODO |
| REQ-COL-09 | 저장은 `INSERT … ON CONFLICT DO NOTHING`의 영향 행 수로 판단하고, 같은 공시의 이벤트가 두 번 발행되지 않는다(동시 실행 포함) | 명세 §8.1 | 통합 | TODO |
| REQ-COL-10 | 저장과 이벤트 발행은 건별 짧은 트랜잭션, DART 호출은 트랜잭션 밖 | 명세 §8.1 | 통합 | TODO |
| REQ-COL-11 | 수집 시 `first_seen_at`(Clock)과 `processing_stage = COLLECTED`를 기록한다 | 명세 §8.1 | 단위 | TODO |
| REQ-COL-12 | ShedLock으로 인스턴스가 둘이어도 한 번만 돈다. 회차 시간 상한(기본 45초)을 넘으면 남은 페이지는 다음 회차로 | 명세 §8.2 | 통합 | TODO |
| REQ-COL-13 | DART status: 013 빈 목록, 020 회차 중단 + 다음 주기 10분 + 관리자 알림, 010/011 즉시 알림 + 수집 중단, 800 5분 후 재시도, 그 외 client 백오프 3회 후 회차 포기 | 명세 §8.3 | 계약 | TODO |
| REQ-COL-14 | `report_nm`이 `[기재정정]`, `[첨부정정]`, `[발행조건확정]` 등으로 시작하면 `is_correction = true`, 채널 알림 없음, 원 공시에 정정됨 표시 | 명세 §8.4 | 단위 | TODO |
| REQ-COL-15 | 종목 마스터는 `corpCode.xml`(corp_code, stock_code, 회사명)과 공식 출처의 시장 구분, 상장주식수로 매 거래일 갱신한다 (PRE-06) | 명세 §8.5 | 배치 | TODO |
| REQ-COL-16 | 백필은 5년치 목록을 일자 단위로 적재해 BACKFILLED로 저장하고 이벤트를 발행하지 않는다. 기준일은 `JobParameters` | 명세 §8.6 | 배치 | TODO |
| REQ-COL-17 | 수집 지연(`first_seen_at − 실제 게시`)을 Micrometer 타이머로 남긴다 | 명세 §8 | 통합 | TODO |

### CLS 공시 분류

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-CLS-01 | 1차 유형은 `report_nm` 정규식으로 정하고, 정규식과 `is_important`의 유일한 출처는 `disclosure_type` 테이블이다 | 명세 §10.1 | 저장소 | TODO |
| REQ-CLS-02 | MVP 유형은 RIGHTS_ISSUE, CB_ISSUE, BUYBACK, STOCK_CANCEL, BONUS_ISSUE, SUPPLY_CONTRACT, MAJOR_STAKE 7종 (충돌 결정) | 명세 §11 | 골든 | TODO |
| REQ-CLS-03 | `disclosure_type`에 OTHER 행을 둔다 | 명세 §11 | 저장소 | TODO |
| REQ-CLS-04 | 잠정실적 공시는 2단계로 미룬다 | 명세 §11 | 수동 | TODO |
| REQ-CLS-05 | 유상증자 세부 유형: 제3자배정만 THIRD_PARTY, 일반공모만 PUBLIC, 주주배정 포함 SHAREHOLDER, 둘 이상 혼합 또는 빈 값 MIXED(통계 미표시) | 명세 §11 | 단위 | TODO |
| REQ-CLS-06 | 세부 유형: CB_ISSUE PRIVATE/PUBLIC, BUYBACK DIRECT/TRUST, MAJOR_STAKE INCREASE/DECREASE/NEW | 명세 §11 | 골든 | TODO |
| REQ-CLS-07 | 유형별 핵심 숫자를 뽑는다(명세 §11 유형 정의 표) | 명세 §11 | 골든 | TODO |
| REQ-CLS-08 | 시총 대비 비율 = 금액 / (직전 거래일 종가 × 현재 상장주식수). 종가가 없으면 금액만 | 명세 §11 | 단위 | TODO |
| REQ-CLS-09 | 원문 파싱은 `document.xml` ZIP의 표에서 라벨 텍스트로 값을 찾고, 쉼표와 단위를 지워 `BigDecimal`로 바꾼다. 라벨이 없으면 UNCERTAIN (PRE-04) | 명세 §11 | 단위 | TODO |
| REQ-CLS-10 | 파싱 실패, 필수 숫자 누락, MIXED는 `confidence = UNCERTAIN`. 통계 블록을 생략하고 요약만 보낸다 | 명세 §11 | 단위 | TODO |
| REQ-CLS-11 | 파싱 실패는 UNCERTAIN으로 흡수해 이벤트 체인을 끊지 않고, 상세 API 호출 실패는 예외로 올려 복구 경로를 탄다 | 명세 §11 | 통합 | TODO |
| REQ-CLS-12 | UNCERTAIN 건은 `classify_review` 뷰로 모은다 | 명세 §11 | 저장소 | TODO |
| REQ-CLS-13 | 정정 공시는 분류하되 `DisclosureClassifiedEvent.notify = false` | 명세 §11 | 단위 | TODO |
| REQ-CLS-14 | 유형별 실제 공시 20건씩(총 140건) 골든셋에서 분류 정확도 95% 이상 | 명세 §11 | 골든 | TODO |
| REQ-CLS-15 | 분류 일정이 늦어지면 STOCK_CANCEL, BONUS_ISSUE, MAJOR_STAKE를 먼저 빼고 4종(유상증자, CB, 자사주, 공급계약)을 유지한다 | 기획 §7, 명세 §2 | 수동 | TODO |
| REQ-CLS-16 | 상세 API 엔드포인트와 필드명은 공식 문서 기반 매핑표(PRE-05)에 있는 것만 쓴다 | 명세 §11 | 계약 | TODO |

### STAT 통계

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-STAT-01 | 통계는 알림 시점에 계산하지 않는다. 배치가 집계하고 실시간 경로는 `type_stat`을 조회만 한다 | 기획 §5, 명세 §10 | 수동 | TODO |
| REQ-STAT-02 | D0: 수집 시각이 거래일 15:30 이전이면 그날, 아니면 다음 거래일 | 기획 §6, 명세 §10.2 | 단위 | TODO |
| REQ-STAT-03 | 백필 공시(수집 시각 없음)의 D0는 `rcept_dt`의 다음 거래일 (OQ-11) | 명세 §10.2 | 단위 | TODO |
| REQ-STAT-04 | D0는 `eventReturnJob`이 지수 일봉이 쌓인 뒤 확정한다 | 명세 §10.2 | 배치 | TODO |
| REQ-STAT-05 | 수익률은 수정종가 단순수익률 `P_t / P_{t-1} − 1` | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-06 | 기준 지수는 코스피 종목 코스피, 코스닥 종목 코스닥 | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-07 | 추정 구간 D−250～D−30 거래일, OLS 시장모형 | 기획 §6, 명세 §10.3 | 단위 | TODO |
| REQ-STAT-08 | 추정 구간 유효 관측치가 120일 미만이면 시장조정모형을 쓰고 `model = MARKET_ADJ`로 기록한다 | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-09 | 계산 창은 CAR(0,0), CAR(0,+1), CAR(0,+5), CAR(0,+20) (충돌 결정) | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-10 | 창 안에 거래정지일(거래량 0)이 있으면 그 창은 null | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-11 | 같은 종목에 D−5～D+20 사이 다른 중요 공시가 있으면 CONTAMINATED로 집계에서 뺀다 | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-12 | 표본에서 빠진 사건은 `excluded_reason`(CONTAMINATED, NO_PRICE, NO_ESTIMATION)을 남긴다 | 명세 §10.3 | 배치 | TODO |
| REQ-STAT-13 | D0 이후 데이터는 추정 구간, 필터, 표본 선택에 들어가지 않는다 | 명세 §10.3 | 단위 | TODO |
| REQ-STAT-14 | 집계 키는 (type_code, sub_type, market, window), market에 ALL 포함 | 명세 §10.4 | 저장소 | TODO |
| REQ-STAT-15 | mean_car는 상, 하위 1% 윈저라이즈 후 평균, median_car는 윈저라이즈 없음, win_rate는 CAR가 0보다 큰 비율, t_stat = 평균 / (표준편차 / √n) | 명세 §10.4 | 저장소 | TODO |
| REQ-STAT-16 | 표본 30건 미만은 `visible = false`로 저장하고 발송, 웹에 노출하지 않는다 | 기획 §6, 명세 §10.4 | 저장소 | TODO |
| REQ-STAT-17 | 집계는 SQL 한 쿼리로 하고 `type_stat`에 upsert한다 | 명세 §10.4 | 저장소 | TODO |
| REQ-STAT-18 | 조회는 Redis(TTL 24시간) → DB. 시장별 표본이 30건 미만이면 ALL로 대체하고 "전체 시장 기준"을 표시한다 | 명세 §10.6 | 통합 | TODO |
| REQ-STAT-19 | 잡 순서: dailyPriceJob(평일 18:00) → eventReturnJob → typeStatJob. 앞 잡이 COMPLETED일 때만 다음 잡 | 명세 §10.5 | 배치 | TODO |
| REQ-STAT-20 | 배치는 다시 돌려도 결과가 같다(upsert). 기준일은 `JobParameters`, 청크 크기는 설정, 커서나 페이징 리더 | 명세 §10.5 | 배치 | TODO |
| REQ-STAT-21 | KIS 호출은 client의 RateLimiter(설정값)로 제한하고, 접근 토큰은 Redis에 캐시해 만료 전에 하나만 갱신한다 | 명세 §9 | 계약 | TODO |
| REQ-STAT-22 | 초기 가격 적재는 중단 지점부터 재시작할 수 있다 | 명세 §9 | 배치 | TODO |
| REQ-STAT-23 | 무상증자 권리락일에 −30% 이하 수익률 이상치가 없다 | 명세 §9 | 배치 | TODO |
| REQ-STAT-24 | 같은 표본을 `research/`에서 독립 계산해 CAR 평균 차이 0.1%p 이내 | 기획 §10, 명세 §10 | 교차검증 | TODO |

### SUM 요약

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-SUM-01 | 숫자 줄은 파서 값으로 템플릿이 만들고, LLM은 headline(25자)과 reason(60자) 문장만 JSON으로 만든다 (충돌 결정) | 기획 §9, 명세 §12 | 단위 | TODO |
| REQ-SUM-02 | 요약 대상은 채널 발송 대상과 관심종목 사용자가 있는 공시. 그 밖은 요약 없이 COMPLETED | 명세 §12 | 통합 | TODO |
| REQ-SUM-03 | 원문은 앞 4,000자만 보내고 파싱 값을 확정 사실로 함께 넣는다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-04 | 검증: JSON과 두 필드가 없으면 폴백, 길이 초과는 잘라내기, 금지어(허용어 먼저 제거)나 확정 값에 없는 숫자가 있으면 폴백 + 로그 | 명세 §12 | 단위 | TODO |
| REQ-SUM-05 | 숫자 비교 전 단위를 정규화한다(쉼표, 억, 조, 만, %). 허용 오차는 OQ-15 | 명세 §12 | 단위 | TODO |
| REQ-SUM-06 | 5초 초과, 예산 서킷, 검증 실패 시 규칙 기반 폴백 문장으로 바로 발송 경로를 잇는다 (충돌 결정) | 명세 §12 | 단위 | TODO |
| REQ-SUM-07 | LLM 장애 시에도 발송이 5초 이상 지연되지 않는다 | 명세 §12 | 통합 | TODO |
| REQ-SUM-08 | 유형별 폴백 템플릿은 `module-summary/src/main/resources/templates/fallback.yml` | 명세 §12 | 단위 | TODO |
| REQ-SUM-09 | 월 토큰 사용량을 Redis 카운터에 더하고, 설정 한도를 넘으면 client가 서킷을 열어 폴백만 쓴다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-10 | 모델은 Spring AI `ChatClient` 설정으로 바꾸고, 로컬과 테스트는 가짜 구현을 쓴다 | 명세 §12 | 수동 | TODO |
| REQ-SUM-11 | 골든셋 140건 중 요약 검증 실패율 10% 이하 | 명세 §12 | 골든 | TODO |

### DIS 면책

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-DIS-01 | SHORT 문구: "※ 과거 통계와 공시 사실이며 투자 권유가 아닙니다. 투자 판단과 책임은 본인에게 있습니다." (충돌 결정) | 기획 §4 F8, 명세 v1 §9.4 | 단위 | TODO |
| REQ-DIS-02 | LONG 문구는 웹 하단, `/disclaimer`, `/start` 첫 메시지에 쓴다. 본문은 OQ-14 | 명세 §12.1 | 수동 | TODO |
| REQ-DIS-03 | 면책 문구는 common의 `Disclaimer` 상수 한 곳에서 관리하고 문장을 복사하지 않는다 | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-04 | 모든 텔레그램 메시지는 SHORT로 끝난다 | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-05 | 웹 모든 페이지 푸터에 SHORT와 `/disclaimer` 링크 | 명세 §12.1 | 통합 | TODO |
| REQ-DIS-06 | 통계 블록 바로 아래 "과거 결과는 미래 수익을 보장하지 않습니다"를 붙인다 | 명세 v1 §9.4, 명세 §12.1 | 단위 | TODO |
| REQ-DIS-07 | API 응답 `meta.disclaimer`에 SHORT를 응답 래퍼가 자동으로 넣는다 | 명세 §12.1, §14.3 | 통합 | TODO |
| REQ-DIS-08 | `/start` 첫 메시지에 LONG을 보낸다 | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-09 | 금지어 목록은 `forbidden-words.txt` 하나이고 요약 검증기와 빌드 테스트가 함께 쓴다 | 명세 §12 | 단위 | TODO |
| REQ-DIS-10 | 템플릿, 프롬프트, 메시지 파일 전체를 빌드 시 금지어로 검사한다 | 명세 §12 | 단위 | TODO |
| REQ-DIS-11 | 금지어 검사는 본문에만 하고 면책은 검사 통과 후 붙인다 (OQ-10) | 명세 §12 | 단위 | TODO |
| REQ-DIS-12 | 통계 표현은 방향을 단정하지 않는 중립 표현을 쓴다("상승 비율" 대신 "양(+)인 비율") (충돌 결정) | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-13 | 채널 설명에 면책 문구를 고정한다 | 명세 §13.4 | 수동 | TODO |

### SND 발송

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-SND-01 | 채널 발송 대상은 `is_important = true`이고 정정이 아닌 공시 | 명세 §13.1 | 단위 | TODO |
| REQ-SND-02 | 개인 발송 대상은 관심종목 AND 알림 켜짐 AND 방해금지 시간 아님. 관심종목이면 모든 유형 (OQ-13) | 명세 §13.1 | 단위 | TODO |
| REQ-SND-03 | 메시지 조립 → Redis Stream(`notify:outbound`, 그룹 `senders`) 적재 → 워커 전송 → `send_log`. 적재가 끝나면 COMPLETED | 명세 §13 | 통합 | TODO |
| REQ-SND-04 | 워커는 단일 스레드 `XREADGROUP BLOCK 2000`, 성공 또는 영구 실패 후 `XACK`. 메시지 단위 예외로 루프가 죽지 않는다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-05 | 서버 시작 시 `XPENDING`의 미확인 메시지를 다시 처리한다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-06 | Redis 토큰 버킷(Lua 원자 처리): 전역 초당 25건, 채팅별 1초당 1건, 채널 분당 20건 | 명세 §13.2 | 단위 | TODO |
| REQ-SND-07 | 토큰이 없으면 지연 큐(`notify:delayed` ZSET)로 옮기고, 1초마다 만기 메시지를 스트림으로 되돌린다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-08 | `send_log` UNIQUE(rcept_no, destination_type, chat_id). SENDING 선기록, 충돌 시 SENT/FAILED/BLOCKED는 건너뛰고 SENDING은 재전송(최소 한 번) | 명세 §13.3 | 통합 | TODO |
| REQ-SND-09 | 결과 처리: 성공 SENT + latency_ms, 429 retryAfter 뒤 지연 + 전역 정지, 403 BLOCKED + subscriber 비활성, 400 FAILED + 관리자 알림, 5xx 백오프 3회 + 지연 1회 후 FAILED | 명세 §13.3 | 통합 | TODO |
| REQ-SND-10 | `parse_mode=HTML`, 회사명, 요약 등 외부 문자열은 `<`, `>`, `&`를 이스케이프하고 링크 미리보기를 끈다 | 명세 §12.1 | 단위 | TODO |
| REQ-SND-11 | 메시지 구성: [유형] 회사명 (시장), 사실 줄, 통계 블록(표본 수, 기간, 5일 누적 초과수익률 평균, 중앙값, 양(+)인 비율), 상세 링크, SHORT | 기획 §4, 명세 §12.1 | 단위 | TODO |
| REQ-SND-12 | 사용자 1,000명 발송 부하 테스트에서 429 없이 끝나고 소요 시간을 기록한다 | 기획 §7, 명세 §13 | 통합 | TODO |
| REQ-SND-13 | 서버 강제 종료 후 재시작 시 미발송 메시지가 빠짐없이 전송되고, 중복은 SENDING 상태였던 건에서만 생긴다 | 명세 §13 | 통합 | TODO |

### BOT 개인 봇

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-BOT-01 | 명령은 /start, /add, /remove, /list, /quiet, /stop, /help (동작은 명세 §13.5 표) | 기획 §4 F6, 명세 §13.5 | 통합 | TODO |
| REQ-BOT-02 | 관심종목은 무료 최대 5개, 코스피, 코스닥 종목만 | 명세 §13.5 | 단위 | TODO |
| REQ-BOT-03 | 명령어 외 자유 텍스트에는 /help 안내만 돌려주고 1:1 질의응답을 하지 않는다 | 기획 §2, 명세 §13.5 | 단위 | TODO |
| REQ-BOT-04 | /stop 후 30일이 지난 subscriber는 배치로 삭제한다 | 명세 §13.5, §15.2 | 배치 | TODO |
| REQ-BOT-05 | 운영은 Webhook(`POST /telegram/webhook`, app-server, `secret_token` 헤더 검증), 로컬은 롱 폴링 (OQ-07) | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-06 | Webhook은 secret 불일치에 401, 처리 중 예외에도 200을 돌려주고 같은 `update_id`(24시간)를 두 번 처리하지 않는다 | 명세 §6.3 | 통합 | TODO |
| REQ-BOT-07 | 종목명 검색은 `stock_master` 앞부분 일치 3개까지 인라인 키보드로 보여준다 | 명세 §13.5 | 저장소 | TODO |
| REQ-BOT-08 | 봇 응답 문구는 `messages*.properties`에 두고 금지어 검사를 받는다 | 명세 §13.5 | 단위 | TODO |
| REQ-BOT-09 | BOT-\* 오류 코드는 해당 안내 문구로 응답하고, 그 밖의 오류는 일반 오류 안내 | 명세 §6.3 | 단위 | TODO |

### WEB 웹

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-WEB-01 | Thymeleaf + htmx + Chart.js 서버 렌더링, 로그인 없는 읽기 전용. 쓰기 엔드포인트를 만들지 않는다 | 기획 §5, 명세 §14 | 통합 | TODO |
| REQ-WEB-02 | 라우트와 캐시 시간은 명세 §14.1 표(`/` 30초, `/d/{rceptNo}` 5분, `/stats` 1시간, `/c/{stockCode}` 10분, 정적 1일) | 명세 §14.1 | 통합 | TODO |
| REQ-WEB-03 | 공시 상세 URL은 rcept_no를 그대로 쓰고 원문 링크는 `dart.fss.or.kr/dsaf001/main.do?rcpNo={rceptNo}` | 명세 §14.1 | 단위 | TODO |
| REQ-WEB-04 | rceptNo는 14자리 숫자, stockCode는 6자리 숫자만 허용하고 어긋나면 404 | 명세 §14.2 | 통합 | TODO |
| REQ-WEB-05 | 외부 문자열은 `th:text`로만 출력한다. `th:utext` 금지 | 명세 §14.2 | 단위 | TODO |
| REQ-WEB-06 | 컨트롤러 → QueryService → 화면 전용 View record. 엔티티를 템플릿이나 JSON에 넘기지 않는다 | 명세 §14.2 | 수동 | TODO |
| REQ-WEB-07 | 차트로 보여주는 숫자는 표로도 제공한다 | 명세 §14.2 | 수동 | TODO |
| REQ-WEB-08 | 응답은 `Cache-Control`로 리버스 프록시가 캐시하고, 애플리케이션은 Caffeine으로 조회 결과를 캐시한다 | 명세 §14.2 | 통합 | TODO |
| REQ-WEB-09 | 상세 페이지마다 title, description(핵심 숫자 한 줄), `sitemap.xml` 매일 생성 | 명세 §14.2 | 통합 | TODO |
| REQ-WEB-10 | 내부 JSON API 3개(명세 §14.3). 성공은 `data`와 `meta`(asOf, disclaimer), 오류는 ProblemDetail, CORS는 같은 출처만 | 명세 §14.3 | 통합 | TODO |
| REQ-WEB-11 | `/about/method`와 통계 페이지에 계산 방법, 생존 편향 한계, 제외 사유별 건수를 보여준다 | 명세 §9, §14.1 | 수동 | TODO |
| REQ-WEB-12 | 공시 발생 후 1분 안에 상세 페이지를 조회할 수 있다 | 명세 §14 | 통합 | TODO |
| REQ-WEB-13 | Lighthouse 모바일 성능 80점 이상 | 명세 §14 | 수동 | TODO |
| REQ-WEB-14 | `/actuator/health`는 외부에 공개하지 않는다(리버스 프록시 차단) | 명세 §14.1 | 수동 | TODO |

### DB 스키마

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-DB-01 | PostgreSQL 16, Flyway. 마이그레이션은 `persistence/src/main/resources/db/migration/` (ADR-0002) | 명세 §16 | 저장소 | TODO |
| REQ-DB-02 | 시각 컬럼은 `timestamptz`, 애플리케이션에서 KST로 바꾼다 | 명세 §16 | 저장소 | TODO |
| REQ-DB-03 | 테이블은 그 기능 단계의 마이그레이션(V1～V7)에서 만든다 | 명세 §16 | 수동 | TODO |
| REQ-DB-04 | 테이블, 컬럼, 제약, 인덱스는 명세 §16 스키마를 따른다 | 명세 §16 | 저장소 | TODO |
| REQ-DB-05 | `disclosure`에 processing_stage, stage_updated_at, retry_count, version을 둔다 (ADR-0003) | 명세 §16 | 저장소 | TODO |
| REQ-DB-06 | `daily_price`는 연 단위 파티션 + DEFAULT 파티션, 다음 해 파티션은 12월에 배치가 만든다 | 명세 §16 | 저장소 | TODO |
| REQ-DB-07 | ShedLock 테이블과 Spring Batch 메타 테이블은 V1에서 만든다 | 명세 §7.5, §16 | 저장소 | TODO |
| REQ-DB-08 | `facts` JSONB는 유형별 record로 매핑하고 `Map`을 domain 밖으로 내보내지 않는다 | 명세 §16 | 단위 | TODO |
| REQ-DB-09 | JPA 연관관계 매핑을 쓰지 않고 ID로 참조한다. enum 컬럼은 STRING이고 값은 CHECK 제약과 같다 | 명세 §16 | 저장소 | TODO |
| REQ-DB-10 | 컬럼 삭제와 이름 변경은 두 번에 나눈다(추가 → 코드 전환 배포 → 제거) | 명세 §7.5 | 수동 | TODO |

### NFR 비기능

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-NFR-01 | `first_seen_at` → 채널 전송 완료 지연 중앙값 90초 이내, p95 3분 이내 | 기획 §11, 명세 §15 | 수동 | TODO |
| REQ-NFR-02 | 평일 07:00～20:00 수집 성공률 99% 이상(폴링 회차 기준) | 명세 §15 | 수동 | TODO |
| REQ-NFR-03 | 매 거래일 21:00까지 `type_stat` 갱신 완료 | 명세 §15 | 수동 | TODO |
| REQ-NFR-04 | 월 운영비 5만 원 이하 | 기획 §2, 명세 §15 | 수동 | TODO |

### OPS 운영

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-OPS-01 | 지표와 알림 조건은 명세 §15.1 표를 따르고, 지표는 해당 기능 단계에서 함께 심는다 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-02 | 장애 알림은 Grafana 알림 규칙 → 관리자 전용 봇. 서비스 봇과 토큰을 분리한다 | 기획 §5, 명세 §15.1 | 수동 | TODO |
| REQ-OPS-03 | 단일 서버 Docker Compose(caddy, app-server, postgres, redis, prometheus, grafana), app-batch는 호스트 cron으로 실행 | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-04 | 배포는 이미지 교체(`docker compose pull && up -d app-server`) | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-05 | PostgreSQL은 매일 `pg_dump`를 오브젝트 스토리지에 7일 보관한다 | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-06 | 개인정보는 chat_id뿐이고, 로그에는 chat_id 뒤 4자리만 남긴다 | 명세 §7.4, §15.2 | 단위 | TODO |
| REQ-OPS-07 | `send_log`는 90일 지난 행을 월 1회 삭제한다 | 명세 §15.2 | 배치 | TODO |
| REQ-OPS-08 | 시크릿은 서버 `.env`(권한 600)로 주입하고 레포에는 `.env.example`만, GitHub Actions에는 배포용 SSH 키만 둔다 | 명세 §7.1 | 수동 | TODO |
| REQ-OPS-09 | 매주 발송 실패와 지연 로그, 오분류 샘플 10건, 권유성 표현 무작위 5건, AI 비용을 점검한다 | 기획 §10 | 수동 | TODO |

### TEST 테스트 전략

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-TEST-01 | 테스트 계층과 위치는 명세 §7.6 표를 따른다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-02 | `./gradlew test`는 도커 없이, `./gradlew integrationTest`는 Testcontainers로 돈다 | 명세 §4.1 | 수동 | TODO |
| REQ-TEST-03 | H2를 쓰지 않고 Testcontainers PostgreSQL로 저장소를 검증한다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-04 | 명세 임계값은 바로 위와 아래를 모두 테스트한다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-05 | LLM은 가짜 구현으로 테스트하고 실제 호출 테스트는 기본 빌드에서 뺀다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-06 | 모든 client는 녹화한 실제 응답(인증 값 제거)으로 WireMock 계약 테스트를 가진다 | 명세 §7.6 | 계약 | TODO |

### CI CI, 배포

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-CI-01 | 모든 PR에서 `harness.yml` 센서가 돈다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-02 | `ci.yml`은 모든 PR과 develop 푸시에 build(단위, 아키텍처, spotlessCheck), integrationTest, JaCoCo(domain, 모듈 70% 이상)를 돌린다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-03 | `release.yml`은 main 푸시에 Jib 이미지 → GHCR → SSH 배포 → 헬스체크 실패 시 이전 태그로 롤백 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-04 | `nightly.yml`은 매일 03:00 실제 DART API 스모크 테스트로 응답 스키마 변화를 감지한다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-05 | 브랜치, 커밋, 이슈, PR은 `git-convention.md`를 따른다 | 명세 §7.7 | 수동 | TODO |

### PRE 착수 전 확인

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-PRE-01 | OpenDART 일일 호출 한도와 백필, 폴링, 상세 조회 호출 수 추정, `pblntf_ty`로 백필 범위 축소 가능 여부 (1단계 전) | 기획 §10, 명세 §18 | 수동 | TODO |
| REQ-PRE-02 | `list.json`의 같은 날 안 정렬이 접수 순인지 (1단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-03 | KIS 수정주가 범위, 초당 한도, 상장폐지 조회, 토큰 발급 제한, 일자별 상장주식수, 오류 코드 (2단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-04 | 공시서류원본 API가 거래소 공시(공급계약, 주식소각) 원문을 주는지, 유형별 샘플 10건 파싱 가능 여부 (4단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-05 | 주요사항보고서(DS005), 지분공시(DS004) 엔드포인트와 필드명 매핑표 (4단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-06 | 종목 마스터의 시장 구분, 상장주식수 공식 출처 (1단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-07 | 텔레그램 채널, 서비스 봇, 관리자 봇 이름 선점 (6단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-08 | LLM 제공자와 월 예산 상한 (5단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-09 | 서비스명 기준 도메인 확보 (7단계 전) | 명세 §18 | 수동 | TODO |
| REQ-PRE-10 | Spring Boot 4.x와 Spring AI, Resilience4j, ShedLock, QueryDSL, Testcontainers, WireMock 호환 버전 조합 (0단계 전) | 명세 §18 | 수동 | TODO |

### GATE 현실성 점검 게이트

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-GATE-01 | 게이트 0: 기능 목록에 투자 판단 조언 표현이 없는지 법률 점검 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-02 | 게이트 0: OpenDART 인증키 발급, 목록과 원문 API 실제 호출 성공, 일 호출 한도 확인 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-03 | 게이트 0: 과거 5년 일봉 확보 가능 여부, 상장폐지 종목 포함 여부 확인 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-04 | 게이트 0: 설문 30명 이상, "공시와 과거 통계를 받으면 쓰겠다" 50% 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-05 | 게이트 0: "공시 + 과거 반응 통계" 결합 서비스 경쟁 재검색 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-06 | 게이트 1: 3개 이상 유형에서 결과 부호가 선행 연구와 같다(예: 제3자배정 양, 일반공모 음) | 기획 §10, 명세 §10 | 게이트 | TODO |
| REQ-GATE-07 | 게이트 1: Python 교차검증 오차 0.1%p 이내 (REQ-STAT-24) | 기획 §10 | 게이트 | TODO |
| REQ-GATE-08 | 게이트 1: MVP 유형 중 4개 이상이 표본 30건 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-09 | 게이트 1: 공시 발생부터 통계 조회까지 1초 이내 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-10 | 게이트 1: 제외 사유별 건수 리포트로 생존 편향 크기를 확인 | 명세 §10 | 게이트 | TODO |
| REQ-GATE-11 | 게이트 2: 채널 구독자 + 봇 사용자 1,000명 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-12 | 게이트 2: 주간 활성 비율 30% 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-13 | 게이트 2: 4주 유지율 40% 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-14 | 게이트 2: 주간 샘플 50건 오분류율 5% 이하 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-15 | 게이트 2: 설문 "통계가 유용하다" 60% 이상. 5개 중 4개 이상 통과 시 Go | 기획 §10 | 게이트 | TODO |
| REQ-GATE-16 | 게이트 3: 유사투자자문업 신고 필요 여부를 전문가에게 확인하고, 필요하면 신고 완료 (REQ-LEGAL-05) | 기획 §10 | 게이트 | TODO |
| REQ-GATE-17 | 게이트 3: 활성 사용자 사전 신청에서 3% 이상이 유료 의향 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-18 | 게이트 3: 예상 유료 매출이 월 운영비의 2배 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-19 | 게이트 3: 주당 운영 시간 5시간 이하 | 기획 §10 | 게이트 | TODO |
