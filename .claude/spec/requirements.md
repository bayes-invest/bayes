---
description: Bayes 요구사항 추적표(SSOT). 요구사항마다 ID, 출처, 검증 방법, 상태를 둔다
---

# 요구사항 추적표

> 기준 문서: 기획서 2026-09-22T06:11Z, 명세서 2026-11-05T10:50Z (마지막 동기화 2026-11-05)
> 단계: 확정 (2026-11-14) - 원본은 이 표다. 변경은 이슈 흐름에서 직접 고친다 (`.claude/spec/README.md`)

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
| TODO | 아직 구현 전 | 요구사항을 추가한 작업 |
| WIP | 구현됨, 검증 전 | `implement` |
| DONE | 검증 방법대로 확인됨 (테스트면 REQ 태그가 붙은 테스트 통과) | `write-test`, 수동과 게이트는 사용자 |
| 재검토 | 요구사항이 바뀌어 기존 구현과 테스트가 옛 기준일 수 있음 | 요구사항을 바꾼 작업 |
| 폐기 | 더 이상 요구하지 않음. 행은 남긴다 | 요구사항을 바꾼 작업 |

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

- 테스트는 `@Tag("REQ-…")`(ArchUnit은 `@ArchTag`)로, 계획서는 `> 요구사항:` 줄과 항목별 `(REQ-…)`로 이 표의 ID를 가리킨다
- 열린 질문에 걸린 요구사항은 요구사항 칸 끝에 `(OQ-xx)`를 붙인다
- 모듈 경계 검사(ArchUnit)와 규칙 파일은 ARCH 영역을 따른다

---

## 요구사항

출처 표기: `기획 §N`은 서비스 기획서, `명세 §N`은 기능 명세서 v2의 절 번호, `명세 v1 §N`은 v2 이전 판. `충돌 결정`은 `.claude/spec/README.md`의 충돌 결정 표.
범위 표기: 시각 범위는 시작 포함, 끝 미포함(`07:00 이상 20:00 미만`). 거래일 구간은 양 끝 포함(`D−250부터 D−30까지`).

### LEGAL 법적 전제

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-LEGAL-01 | 종목 추천, 매매 시점 안내를 하지 않고 공시 사실과 과거 통계만 제공한다 | 기획 §1, §2 | 수동 | TODO |
| REQ-LEGAL-02 | 텔레그램 채널은 운영자만 발신하는 단방향으로 운영한다 | 기획 §2 | 수동 | TODO |
| REQ-LEGAL-03 | 텔레그램 채널에 토론 그룹(댓글)을 연결하지 않는다 | 명세 §13.4 | 수동 | TODO |
| REQ-LEGAL-04 | 유료 양방향 채팅방을 만들지 않는다 | 기획 §2 | 수동 | TODO |
| REQ-LEGAL-05 | 범위 밖: 자동매매, 종목 추천, 실시간 시세 표시, 모바일 앱, 유료 리딩 | 기획 §2 | 수동 | TODO |
| REQ-LEGAL-06 | 유료 티어 오픈 전 유사투자자문업 신고 필요 여부를 전문가에게 확인한다. 비상업 운영 중에는 대상이 없고 유료 전환을 정할 때 다시 판단한다 (ADR-0008) | 기획 §8, §10 | 게이트 | 재검토 |
| REQ-LEGAL-07 | 비상업으로 운영한다. 광고, 유료 기능, 후원에 따른 혜택을 두지 않는다 (ADR-0008) | ADR-0008 | 수동 | TODO |

### DATA 데이터 전제

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-DATA-01 | 공시는 OpenDART 공식 API로만 수집한다. 웹 크롤링 금지 | 기획 §2, §5 | 수동 | TODO |
| REQ-DATA-02 | 주가는 지연 일봉만 사용한다. 실시간 시세를 받거나 재배포하지 않는다 | 기획 §2 | 수동 | TODO |
| REQ-DATA-03 | 가격은 KIS 수정주가만 쓰고 원주가와 섞지 않는다 → REQ-DATA-11 (ADR-0008) | 명세 §9 | 배치 | 폐기 |
| REQ-DATA-04 | 과거 공시 5년치와 일봉, 지수로 유형별 통계를 만든다 | 기획 §2, 명세 §8.6, §9 | 배치 | DONE |
| REQ-DATA-05 | MVP 가격 출처는 KIS다. 상장폐지 종목의 시세를 받지 못하면 그 공시는 표본에서 빠진다(기록은 REQ-STAT-14) → REQ-DATA-12 (ADR-0008) | 명세 §9, 충돌 결정 | 배치 | 폐기 |
| REQ-DATA-06 | KRX Open API 일별 데이터에 상장폐지 종목의 폐지 전 시세가 남는지 확인한다. 크롤링은 쓰지 않는다 (ADR-0008, #41). 결과(2026-11-24, #41): 남는다. 2021-01~2026-11 월 첫 거래일 스냅샷 71개에서, 나중에 사라진 종목 399개(유가 67, 코스닥 276, 코넥스 56)가 사라지기 전 날짜 응답에 있었다. 이화전기(024810)는 정리매매 마지막 날 2025-09-09까지 있고 다음 날 빠진다. 거래정지 중에는 행이 빠지지 않고 거래량 0, 전일대비 0으로 남는다(동원F&B 2025-07) | 명세 §9, 충돌 결정 | 게이트 | DONE |
| REQ-DATA-07 | 거래일 캘린더는 코스피 지수 일봉이 존재하는 날짜로 만들고 과거 날짜에만 쓴다. 지수는 지수시세정보의 `idxNm` "코스피", "코스닥" 행의 `clpr`이다. 2020-01-02부터 있고 비거래일은 0건이다 (#70). 별도 테이블 없이 `market_index`의 코스피 행으로 조회한다(`TradingCalendar`, PLAN-46 D3) | 명세 §9 | 단위 | DONE |
| REQ-DATA-08 | 상장주식수는 일봉에 넣지 않고 `stock_master`의 현재 값만 둔다 | 명세 §9 | 저장소 | DONE |
| REQ-DATA-09 | 공개 화면과 메시지에는 표본 30건 이상의 집계 통계만 싣는다. 원시세(가격, 거래량)와 종목별, 날짜별 수익률은 싣지 않는다 (ADR-0008, OQ-23) | ADR-0008 | 수동 | TODO |
| REQ-DATA-10 | 통계를 싣는 웹 화면과 채널 설명에 "KRX 통계정보" 출처를 표시한다 (KRX Open API 약관 제10조 ③) → REQ-DATA-15 (#70) | ADR-0008 | 통합 | 폐기 |
| REQ-DATA-11 | 가격, 지수, 시장 구분, 상장주식수의 서비스 출처는 KRX Open API다. 가격 출처는 도메인 포트 뒤에 둔다. 포트 `MarketDataSource`(domain.market), 구현 `KrxMarketDataSource`, 녹화 응답 계약 테스트 (#44). 앱 연결은 적재 배치 이슈에서 한다. 배치 앱 연결(#46): `BatchApplication`이 `KrxClientConfiguration`을 import한다 → REQ-DATA-14 (#70) | ADR-0008 | 계약 | 폐기 |
| REQ-DATA-12 | 상장폐지 종목도 폐지 전 날짜의 일별 시세로 표본에 넣는다. 해당 기간 데이터가 없으면 그 공시는 표본에서 빠진다(기록은 REQ-STAT-14) | ADR-0008, ADR-0010 | 배치 | DONE |
| REQ-DATA-13 | KIS Open API는 서비스 출처로 쓰지 않고 `research/` 교차검증(내부 연구)에만 쓴다 | ADR-0008 | 수동 | TODO |
| REQ-DATA-14 | 가격, 지수, 시장 구분, 상장주식수의 서비스 출처는 공공데이터포털 금융위원회 주식시세정보, 지수시세정보(V3)다. 제공 시작일은 2020-01-02다. 가격 출처는 도메인 포트 `MarketDataSource` 뒤에 둔다. 응답의 `totalCount`와 받은 행 수가 다르면 실패로 본다. 구현 `PublicDataMarketDataSource`, 배치 앱이 `PublicDataClientConfiguration`을 import한다. 재적재 결과(2026-12-23, #70, 로컬 백필 DB 2020-10-01~2026-11-25): KRX 적재분과 가격 3,938,338행, 지수 3,012행이 모두 같다. 기준일 2026-11-25로 다시 만든 종목 마스터 2,772종목, 이벤트 수익률 68,728건, 유형 통계 84행도 차이가 없다 (PLAN-70) | 사용자 결정 2026-12-23 (#70) | 계약 | DONE |
| REQ-DATA-15 | 통계를 싣는 웹 화면과 채널 설명에 "주가 데이터: 금융위원회 주식시세정보, 지수시세정보 (공공데이터포털, 공공누리 제1유형)" 출처를 표시한다. 웹에서는 "주식시세정보"(https://www.data.go.kr/data/15094808/openapi.do)와 "지수시세정보"(https://www.data.go.kr/data/15094807/openapi.do)에 각각 링크를 건다 (PLAN-70 D2) | 사용자 결정 2026-12-23 (#70) | 통합 | TODO |
| REQ-DATA-16 | 앞으로의 공휴일은 공공데이터포털의 한국천문연구원 특일 정보(`getRestDeInfo`, 쿼리 `solYear`, `_type`)로 매일 06:00에 올해와 다음 해를 받아 저장한다(`holidayJob`, 실행 등록은 REQ-OPS-12). 받지 못하면 저장된 값을 두고 관리자에게 알린다. 연말 휴장일은 공휴일이 아니라 응답에 없어 그해 마지막 평일로 계산한다(PLAN-81 D3). 통계의 거래일 달력(REQ-DATA-07)에는 쓰지 않는다. 이용허락범위 제한 없음, 무료(포털 데이터 15012690, 2026-12-24 확인)라 출처 표시 의무가 없다 | 사용자 결정 2026-12-24 (#81) | 계약 | DONE |

### ARCH 모듈 구조, 의존 방향, 패키지

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-ARCH-01 | 하나의 모노레포, Gradle 멀티모듈. 배포 단위는 app-server(상시), app-batch(cron) 두 bootJar → REQ-ARCH-17 | 명세 §3, 충돌 결정 | 수동 | 폐기 |
| REQ-ARCH-02 | `research/`는 Gradle 빌드에 포함하지 않는다 | 명세 §3 | 수동 | TODO |
| REQ-ARCH-03 | 의존 방향: apps → (modules, persistence, messaging, clients), modules → domain, persistence → domain, messaging → domain, clients → domain. 모두 common을 참조할 수 있다 (ADR-0006) | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-04 | domain은 `jakarta.persistence`와 common만 참조한다(컴파일 때만 쓰는 Lombok의 `@lombok.Generated` 표시는 허용, PLAN-25). Spring Web, HTTP 클라이언트, Spring Data, JDBC 금지 (OQ-02 해결) | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-05 | module-\*은 clients, persistence, messaging, 다른 module을 참조하지 않는다 | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-06 | client끼리 참조하지 않는다 | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-07 | client, persistence, messaging은 modules를 참조하지 않는다 | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-08 | common은 다른 bayes 모듈을 참조하지 않는다 | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-09 | 루트 패키지는 `bayes` 아래 common, domain, persistence, messaging, `client.<이름>`, `module.<이름>`, `app.<이름>` (ADR-0002, ADR-0006, ADR-0007) | 명세 §4.3 | 아키텍처 | DONE |
| REQ-ARCH-10 | 기능 모듈 내부 패키지는 service, scheduler, listener, dto, config | 명세 §4.3 | 수동 | TODO |
| REQ-ARCH-11 | 스케줄러와 리스너에는 비즈니스 로직을 두지 않고 서비스 호출만 한다 | 명세 §4.3 | 수동 | TODO |
| REQ-ARCH-12 | module-\*의 빌드 파일에 client, persistence, messaging 의존을 넣지 않는다. 단일 프로젝트라 모듈 빌드 파일이 없다 (ADR-0007) | 명세 §4.4 | 아키텍처 | 폐기 |
| REQ-ARCH-13 | ArchUnit 규칙은 일부러 위반하는 클래스로 실제 실패하는지 확인한다 | 명세 §4.4 | 아키텍처 | DONE |
| REQ-ARCH-14 | 모듈이 생기면 ArchUnit 규칙의 `allowEmptyShould`를 지운다 | 명세 §4.4 | 아키텍처 | TODO |
| REQ-ARCH-15 | 인자 없는 `now()`를 부르지 않고 주입한 `Clock`으로만 시각을 얻는다 | 명세 §7.1 | 아키텍처 | DONE |
| REQ-ARCH-16 | Spring Boot 4.x 최신 부 버전을 쓰고 버전은 `libs.versions.toml` 한 곳에서 고정한다 (ADR-0001) | 명세 §4.1 | 수동 | TODO |
| REQ-ARCH-17 | 하나의 모노레포, Gradle 멀티모듈. 배포 단위는 app-server(상시), app-sender(상시), app-batch(cron) 세 bootJar (ADR-0005) → REQ-ARCH-21 | 명세 §3 | 수동 | 폐기 |
| REQ-ARCH-18 | persistence와 messaging은 서로 참조하지 않는다 (ADR-0006) | 명세 §4.2 | 아키텍처 | DONE |
| REQ-ARCH-19 | Redis 포트 구현은 persistence에 둔다 (ADR-0006) | 명세 §3 | 아키텍처 | TODO |
| REQ-ARCH-20 | Kafka 어댑터, Avro 스키마와 변환, DLT 설정은 messaging에 둔다 (ADR-0006) | 명세 §3 | 아키텍처 | TODO |
| REQ-ARCH-21 | 단일 Gradle 프로젝트, bootJar 하나. 실행 단위 app-server(상시), app-sender(상시), app-batch(cron)는 진입 클래스(`-Dloader.main`)로 고른다. 계층은 패키지로 나누고 ArchUnit으로 지킨다 (ADR-0007) | 명세 §3 | 수동 | TODO |

### BASE 골격 공통 기반 (의존성 주입, 예외, 이벤트, 설정, 로깅)

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-BASE-01 | 생성자 주입만 쓴다. 필드 주입, 세터 주입, `@Autowired` 금지 | 명세 §5.1 | 아키텍처 | TODO |
| REQ-BASE-02 | 순환 의존을 허용하지 않는다(`allow-circular-references=false`). `@Lazy`로 풀지 않는다 | 명세 §5.1 | 통합 | TODO |
| REQ-BASE-03 | `@Profile`, `@ConditionalOnProperty`는 client 구현 선택에만 쓴다 | 명세 §5.1 | 수동 | TODO |
| REQ-BASE-04 | 기능 모듈은 앱의 `scanBasePackages`로 등록한다 | 명세 §5.2 | 통합 | DONE |
| REQ-BASE-05 | persistence와 client는 앱이 `@Import`로 명시해 등록하고, client 패키지는 컴포넌트 스캔하지 않는다 | 명세 §5.2 | 통합 | DONE |
| REQ-BASE-06 | `RestClient`는 빈으로 노출하지 않고 client 설정 안에서 만들어 포트 구현에 넘긴다 | 명세 §5.2 | 수동 | TODO |
| REQ-BASE-07 | `@EnableScheduling`은 app-server에만 둔다. app-batch에서 폴링 스케줄러가 돌지 않는다 | 명세 §5.2 | 통합 | DONE |
| REQ-BASE-08 | 상세 파서가 빠진 분류 유형이 있으면 앱 기동이 실패한다. OTHER는 상세가 없어 원문을 부르지 않고 확실성을 비운다 | 명세 §5.3 | 단위 | DONE |
| REQ-BASE-09 | `Clock` 빈은 하나, 기준 시간대는 Asia/Seoul | 명세 §5.4 | 단위 | DONE |
| REQ-BASE-10 | 공통 예외는 `BayesException(ErrorCode)`. `ErrorCode`는 코드와 내부용 메시지만 가진다 | 명세 §6.1 | 단위 | DONE |
| REQ-BASE-11 | 외부 오류는 client가 `ExternalSourceException(source, retryable, retryAfter)`로 바꿔 올린다. retryAfter는 상대가 알려준 경우만 | 명세 §6.1, §6.2 | 계약 | DONE |
| REQ-BASE-12 | DART status 010, 011 → EXTERNAL_AUTH_FAILED, retryable false | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-13 | DART status 020 → EXTERNAL_RATE_LIMITED, retryable false | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-14 | DART status 800 → EXTERNAL_UNAVAILABLE, retryable true | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-15 | 타임아웃, 5xx, 연결 실패 → EXTERNAL_UNAVAILABLE, retryable true | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-16 | 응답 역직렬화 실패 → EXTERNAL_BAD_RESPONSE, retryable false | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-17 | 텔레그램 429 → EXTERNAL_RATE_LIMITED, retryable true, retryAfter = 응답의 `retry_after` | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-18 | 텔레그램 403 → RECIPIENT_BLOCKED, retryable false | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-19 | 텔레그램 400 → EXTERNAL_BAD_RESPONSE, retryable false | 명세 §6.2 | 계약 | DONE |
| REQ-BASE-20 | LLM 5초 초과, 예산 서킷 열림 → EXTERNAL_UNAVAILABLE, retryable false | 명세 §6.2 | 단위 | TODO |
| REQ-BASE-21 | 재시도는 client 계층에서만 건다. 타임아웃, 5xx, 연결 실패에 지수 백오프 2, 4, 8초(설정값) | 명세 §6.2 | 계약 | WIP |
| REQ-BASE-22 | 서비스는 재시도하지 않는다 | 명세 §6.2 | 수동 | TODO |
| REQ-BASE-23 | 실패를 결과값으로 돌려주는 곳은 분류 파서와 요약 검증기 두 곳뿐이다 | 명세 §6 | 수동 | TODO |
| REQ-BASE-24 | 예외는 경계 처리기에서 한 번만 ERROR로 기록한다. `catch (Exception e)`는 경계에서만 | 명세 §6 | 수동 | TODO |
| REQ-BASE-25 | 웹: `*_NOT_FOUND`와 경로 변수 형식 오류는 404 템플릿으로 응답한다 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-26 | 웹: 그 밖의 예외는 500 템플릿으로 응답한다 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-27 | 웹과 API 오류 응답 본문에 스택트레이스가 없다(`include-stacktrace=never`, whitelabel 끔) | 명세 §6.3 | 통합 | DONE |
| REQ-BASE-28 | `/api/**` 오류는 `ProblemDetail`에 `code` 속성을 담는다 | 명세 §6.3 | 통합 | DONE |
| REQ-BASE-29 | ErrorCode → HTTP 매핑은 `bayes.module.web` 한 곳에서만 한다 | 명세 §6.3 | 아키텍처 | TODO |
| REQ-BASE-30 | DISCLOSURE_NOT_FOUND, STOCK_NOT_FOUND, 경로 변수 INVALID_INPUT → 404. 쿼리 값의 형식 오류는 400 (PLAN-72 D6) | 명세 §6.3 | 단위 | TODO |
| REQ-BASE-31 | EXTERNAL_\* → 503 | 명세 §6.3 | 단위 | DONE |
| REQ-BASE-32 | 그 밖의 ErrorCode → 500 | 명세 §6.3 | 단위 | DONE |
| REQ-BASE-33 | 비동기 리스너 예외는 `EventFailureHandler`가 rceptNo와 함께 기록하고 `pipeline.failures{stage}`를 올린다 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-34 | `@Scheduled` 예외는 `ErrorHandler`가 기록하고 스케줄은 계속 돈다 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-35 | `@Scheduled`에서 EXTERNAL_AUTH_FAILED가 나면 즉시 관리자 알림 | 명세 §6.3 | 통합 | TODO |
| REQ-BASE-36 | 설정은 `@Validated` `@ConfigurationProperties` record. 필수 키가 없거나 값이 틀리면 기동이 실패한다 | 명세 §6.3, §7.1 | 통합 | DONE |
| REQ-BASE-37 | 관리자 알림(`AdminAlert`) 실패는 예외로 올리지 않고 WARN으로만 남긴다 | 명세 §6.5 | 단위 | DONE |
| REQ-BASE-38 | 같은 제목의 관리자 알림은 10분(설정값)에 한 번만 보낸다 | 명세 §6.5 | 단위 | DONE |
| REQ-BASE-39 | 모듈 간 이벤트 record는 `bayes.domain.event`에 두고 식별자만 담는다 (ADR-0003) | 명세 §7.2 | 아키텍처 | TODO |
| REQ-BASE-40 | 이벤트는 `@Async` + `@TransactionalEventListener(AFTER_COMMIT)`으로 받는다 (ADR-0003) | 명세 §7.2 | 통합 | DONE |
| REQ-BASE-41 | 이벤트 발행은 트랜잭션 안에서 한다. `fallbackExecution`을 켜지 않는다 (ADR-0003) | 명세 §7.2 | 통합 | DONE |
| REQ-BASE-42 | 리스너는 멱등이다. 서비스가 처리 단계를 확인해 이미 지난 단계면 아무것도 하지 않는다 (ADR-0003) | 명세 §7.2 | 통합 | DONE |
| REQ-BASE-43 | 같은 공시의 동시 처리는 `Disclosure`의 `@Version` 낙관적 잠금으로 막는다 | 명세 §7.2 | 통합 | DONE |
| REQ-BASE-44 | 외부 호출(DART, 공공데이터포털, LLM, 텔레그램)은 DB 트랜잭션 밖에서 하고 결과만 짧은 트랜잭션으로 저장한다 | 명세 §7.2 | 통합 | DONE |
| REQ-BASE-45 | 처리 단계는 COLLECTED, CLASSIFIED, SUMMARIZED, COMPLETED, FAILED, BACKFILLED | 명세 §7.3 | 단위 | DONE |
| REQ-BASE-46 | 처리 단계의 허용 전이는 enum이 가지고, 허용되지 않은 전이는 `ILLEGAL_STATE_TRANSITION` | 명세 §7.3 | 단위 | DONE |
| REQ-BASE-47 | 복구 스케줄러는 5분마다 정체된 COLLECTED, CLASSIFIED, SUMMARIZED 건을 단계에 맞는 이벤트로 재발행한다. 접수일 당일 공시만 재발행하고, 지난 건은 FAILED와 관리자 알림 (OQ-12 해결, PLAN-87 D1). COLLECTED부터 만들고, CLASSIFIED와 SUMMARIZED는 요약, 발송 이슈에서 더한다 | 명세 §7.3, 명세 v1 §11.4 | 통합 | WIP |
| REQ-BASE-48 | 재시도가 3회를 넘으면 FAILED로 바꾸고 관리자 알림 | 명세 §7.3, 명세 v1 §11.4 | 통합 | WIP |
| REQ-BASE-49 | BACKFILLED 공시는 복구 스케줄러와 요약, 발송 경로의 대상이 아니다 | 명세 §7.3 | 통합 | WIP |
| REQ-BASE-50 | 배포 없이 바꿀 값은 설정, 바뀌면 코드와 테스트도 바뀌는 명세 기준값은 `static final` 상수 | 명세 §7.1 | 수동 | TODO |
| REQ-BASE-51 | JSON 구조 로그에 traceId, rceptNo, module, event를 남긴다 | 명세 §7.4 | 통합 | TODO |
| REQ-BASE-52 | MDC를 비동기 실행기로 전달한다(`MdcTaskDecorator`) | 명세 §7.4 | 통합 | DONE |
| REQ-BASE-53 | 로깅 인터셉터 하나가 DART `crtfc_key`(쿼리), 텔레그램 토큰(URL 경로), KRX 인증키(요청 헤더 `AUTH_KEY`. 쿼리 `AUTH_KEY`로 보내도 인식되므로 둘 다 가린다, #41)를 가린다. 공공데이터포털 인증키(쿼리 `serviceKey`, 인코딩된 값 포함)도 가린다 (#70). KIS 헤더(`appkey`, `appsecret`) 마스킹은 KIS를 서비스에서 쓰지 않아 뺐다 (ADR-0008, #44) | 명세 §7.4, ADR-0008 | 단위 | DONE |
| REQ-BASE-54 | 금액, 비율, 가격, 사용자에게 보이는 값은 `BigDecimal`, 통계 연산은 `double` | 명세 §7.1 | 수동 | TODO |

### COL 공시 수집

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-COL-01 | OpenDART `list.json`의 당일(KST) 목록을 `sort=date`, `sort_mth=desc`, `page_count=100`으로 읽는다 | 기획 §4 F1, 명세 §8 | 계약 | DONE |
| REQ-COL-02 | 평일 07:00 이상 20:00 미만은 60초 주기 | 명세 §8.2 | 단위 | DONE |
| REQ-COL-03 | 평일 그 밖의 시간은 10분 주기 | 명세 §8.2 | 단위 | DONE |
| REQ-COL-04 | 토, 일은 30분 주기 | 명세 §8.2 | 단위 | DONE |
| REQ-COL-05 | 공휴일은 평일로 취급한다 | 명세 §8.2 | 단위 | DONE |
| REQ-COL-06 | `PollTrigger`가 직전 완료 시각 + 정책 간격으로 다음 실행을 정한다 | 명세 §8.2 | 단위 | DONE |
| REQ-COL-07 | corp_cls Y(코스피), K(코스닥)만 저장한다 | 명세 §8 | 단위 | DONE |
| REQ-COL-08 | 한 회차에 최대 5페이지까지 읽는다 | 명세 §8.1 | 단위 | DONE |
| REQ-COL-09 | 종료 판정은 상장 필터 전 전체 rcept_no 기준으로 한다. 비상장 행만 있는 페이지 뒤의 상장사 공시를 놓치지 않는다 | 명세 §8.1 | 단위 | DONE |
| REQ-COL-10 | 본 rcept_no는 Redis 집합(`collector:seen:{날짜}`, TTL 3일)으로 판정한다. 판정은 `SMISMEMBER`, 표시(`SADD`)는 DB 저장이나 이미 있음 확인이 끝난 뒤에 한다 (PLAN-25 D3) | 명세 §8.1 | 통합 | DONE |
| REQ-COL-11 | Redis 장애 시 모든 행을 신규로 보고 최대 페이지까지 읽는다 | 명세 §8.1 | 통합 | DONE |
| REQ-COL-12 | 페이지 전체가 본 것이면 종료한다. PRE-02 확인 전에는 연속 2페이지가 본 것일 때 종료 | 명세 §8.1 | 단위 | DONE |
| REQ-COL-13 | 저장은 `INSERT … ON CONFLICT DO NOTHING`의 영향 행 수로 판단한다 | 명세 §8.1 | 저장소 | DONE |
| REQ-COL-14 | 같은 공시의 이벤트는 동시 실행에서도 한 번만 발행된다 | 명세 §8.1 | 통합 | DONE |
| REQ-COL-15 | 저장과 이벤트 발행은 건별 짧은 트랜잭션에서 하고 DART 호출은 트랜잭션 밖에서 한다 | 명세 §8.1 | 통합 | DONE |
| REQ-COL-16 | 수집 시 `first_seen_at`(Clock)과 `processing_stage = COLLECTED`를 기록한다 | 명세 §8.1 | 단위 | DONE |
| REQ-COL-17 | ShedLock으로 인스턴스가 둘이어도 폴링은 주기마다 한 번만 돈다. 잠금은 다음 회차까지의 최소 간격에서 5초를 뺀 시간 동안 유지한다 (PLAN-25 리뷰 L1) | 명세 §8.2 | 통합 | DONE |
| REQ-COL-18 | 회차 시간 상한(기본 45초, 설정값)을 넘으면 남은 페이지는 다음 회차로 미룬다. 상한은 회차 안의 대상(전날, 당일)마다 따로 잰다. `lockAtMostFor`는 대상 두 개의 상한을 합친 것보다 길다 (PLAN-25 재리뷰 1) | 명세 §8.2 | 단위 | DONE |
| REQ-COL-19 | DART status 013은 빈 목록으로 보고 정상 종료한다 | 명세 §8.3 | 계약 | DONE |
| REQ-COL-20 | DART status 020이면 회차를 중단하고 다음 주기를 10분으로 늘리고 관리자 알림 | 명세 §8.3 | 단위 | DONE |
| REQ-COL-21 | DART status 010, 011이면 즉시 관리자 알림 후 수집을 중단한다 | 명세 §8.3 | 단위 | DONE |
| REQ-COL-22 | DART status 800이면 5분 후 다시 시도한다 | 명세 §8.3 | 단위 | DONE |
| REQ-COL-23 | 그 밖의 오류는 client 백오프 3회 후에도 실패하면 그 회차를 포기한다 | 명세 §8.3 | 단위 | DONE |
| REQ-COL-24 | `report_nm`이 `[기재정정]`, `[첨부정정]`, `[첨부추가]`, `[변경등록]`, `[연장결정]`, `[발행조건확정]`, `[정정명령부과]`, `[정정제출요구]`로 시작하면 `is_correction = true` (개발가이드 접두 표기, PLAN-25 D7) | 명세 §8.4 | 단위 | DONE |
| REQ-COL-25 | 정정 공시는 같은 회사, 같은 유형의 원 공시를 찾아 `original_rcept_no`로 잇는다. 못 찾으면 일반 공시처럼 분류만 한다 | 명세 §8.4 | 저장소 | DONE |
| REQ-COL-26 | 종목 마스터의 corp_code, stock_code, 회사명은 OpenDART `corpCode.xml`에서 가져온다 | 명세 §8.5 | 계약 | TODO |
| REQ-COL-27 | 종목 마스터의 시장 구분과 상장주식수는 공식 출처에서 가져온다 (PRE-06) | 명세 §8.5 | 계약 | DONE |
| REQ-COL-28 | `stockMasterJob`은 평일 18:00 `dailyStatJob` 다음에 전 평일 시세 응답으로 종목 마스터를 upsert한다 (PLAN-70 D1) | 명세 §8.5, §10.5 | 배치 | TODO |
| REQ-COL-29 | 백필은 5년치 목록을 일자 단위 청크로 적재하고 `processing_stage = BACKFILLED`로 저장한다 | 명세 §8.6 | 배치 | DONE |
| REQ-COL-30 | 백필 경로는 이벤트를 발행하지 않는다 | 명세 §5.2, §8.6 | 통합 | DONE |
| REQ-COL-31 | 수집 지연(`first_seen_at − 실제 게시`)을 Micrometer 타이머로 남긴다 | 명세 §8 | 통합 | TODO |
| REQ-COL-32 | 평일 07:00 이상 20:00 미만에는 10분(설정값)마다 당일 목록을 마지막 페이지(`total_page`)까지 읽어 앞선 회차가 놓친 공시를 등록한다. 이 회차는 REQ-COL-08의 5페이지 상한과 REQ-COL-12의 본 것 페이지 종료를 적용하지 않는다. 일반 회차와 같은 잠금을 쓰고, 시간 상한은 따로 둔다(기본 120초, 설정값, PLAN-25 D5) (PRE-02 결과 전 안전망) | 사용자 결정 2026-11-14 (#32) | 단위 | DONE |
| REQ-COL-33 | 회차의 날짜가 직전 회차보다 뒤면, 그 회차에서 직전 회차 날짜의 목록을 마지막 페이지까지 읽는다. 끝까지 읽지 못하면(일시 장애, 시간 상한) 다음 회차에서 다시 읽고, 다시 해도 안 되는 오류면 관리자 알림 후 포기한다. 전날 읽기의 실패는 당일 읽기를 막지 않는다(호출 한도, 인증, 점검은 회차를 멈춘다). 직전 회차가 이틀 이상 전이면 그 하루만 읽고 사이 날은 백필로 메운다. 재시작하면 다시 읽기 상태는 사라진다 (자정 전후 접수분, PLAN-25 D4, 리뷰 L2, 재리뷰 1, 3, 4) | 사용자 결정 2026-11-14 (#25) | 단위 | DONE |
| REQ-COL-34 | 수집 시 `report_nm` 끝 공백을 지워 저장한다 (PLAN-25 D6) | 사용자 결정 2026-11-14 (#25) | 단위 | DONE |
| REQ-COL-35 | 필수 값이 빠졌거나 DB 제약을 어겨 저장할 수 없는 행은 건너뛰고 관리자 알림 후 본 것으로 표시한다. DB 연결 장애 같은 일시 오류는 회차를 멈추고 관리자 알림 (PLAN-25 리뷰 L3) | 사용자 결정 2026-11-14 (#25) | 단위 | DONE |
| REQ-COL-36 | 백필은 `stock_code`가 있고 `corp_cls`가 Y, K, E인 행을 저장하고 `corp_cls`를 함께 남긴다. N(코넥스)과 종목코드가 없는 행은 저장하지 않는다. DART 목록의 `corp_cls`는 조회 시점 값이라 상장폐지된 회사는 E로 나오고, Y, K만 저장하면 상장폐지 회사의 과거 공시가 빠진다(2021-02-15 거래소공시 326건 중 E와 종목코드가 있는 행 43건). `corp_cls`는 공시 당시 시장이 아니다 (OQ-22) | 사용자 결정 2026-11-24 (#39, PLAN-39 D1) | 단위 | DONE |

### CLS 공시 분류

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-CLS-01 | 1차 유형은 `report_nm` 정규식으로 정하고, 정규식과 `is_important`의 유일한 출처는 `disclosure_type` 테이블이다. 정규식은 공백을 지운 제목에 `find`로 맞추고, 둘 이상 맞거나 아무것도 안 맞으면 OTHER | 명세 §10.1 | 저장소 | DONE |
| REQ-CLS-02 | MVP 유형은 7종이다: RIGHTS_ISSUE, CB_ISSUE, BUYBACK, STOCK_CANCEL, BONUS_ISSUE, SUPPLY_CONTRACT, MAJOR_STAKE | 명세 §11, 충돌 결정 | 골든 | DONE |
| REQ-CLS-03 | RIGHTS_ISSUE: `report_nm`에 "유상증자결정"(자회사, 종속회사의 주요경영사항과 유무상증자결정은 OTHER, PLAN-48 D3, D4), 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-04 | CB_ISSUE: "전환사채권발행결정", 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-05 | BUYBACK: "자기주식취득결정" 또는 "자기주식취득신탁계약체결결정", 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-06 | STOCK_CANCEL: "주식소각결정"(자회사의 주요경영사항은 OTHER, PLAN-48 D3), 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-07 | BONUS_ISSUE: "무상증자결정"(유무상증자결정은 OTHER, PLAN-48 D4), 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-08 | SUPPLY_CONTRACT: "단일판매ㆍ공급계약체결"(해지 제외, 자율공시 포함, 자회사의 주요경영사항은 OTHER, PLAN-48 D3), 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-09 | MAJOR_STAKE: "주식등의대량보유상황보고서"(일반, 약식 모두. 중요 공시가 아니다, PLAN-48 D1), 상세는 공시 원문(`document.xml`, PLAN-84 D3) | 명세 §11 | 골든 | DONE |
| REQ-CLS-10 | `disclosure_type`에 OTHER 행을 둔다 | 명세 §11 | 저장소 | DONE |
| REQ-CLS-11 | 잠정실적 공시는 2단계로 미룬다 | 명세 §11, 충돌 결정 | 수동 | TODO |
| REQ-CLS-12 | 유상증자: 증자방식에 "제3자배정"만 있으면 THIRD_PARTY | 명세 §11 | 단위 | DONE |
| REQ-CLS-13 | 유상증자: "일반공모"만 있으면 PUBLIC | 명세 §11 | 단위 | DONE |
| REQ-CLS-14 | 유상증자: "주주배정"이 있으면(후 실권주 일반공모 포함) SHAREHOLDER | 명세 §11 | 단위 | DONE |
| REQ-CLS-15 | 유상증자: 두 방식 이상 혼합이거나 빈 값이거나 "주주우선공모"이면(PLAN-84 D4) MIXED, 통계 미표시 | 명세 §11 | 단위 | DONE |
| REQ-CLS-16 | CB_ISSUE 세부 유형은 PRIVATE, PUBLIC | 명세 §11 | 골든 | DONE |
| REQ-CLS-17 | BUYBACK 세부 유형은 DIRECT, TRUST | 명세 §11 | 골든 | DONE |
| REQ-CLS-18 | MAJOR_STAKE 세부 유형은 INCREASE, DECREASE, NEW, UNCHANGED(보유비율이 직전 보고와 같음, PLAN-84 D5) | 명세 §11 | 골든 | DONE |
| REQ-CLS-19 | RIGHTS_ISSUE 핵심 숫자: 조달금액, 시총 대비 비율, 자금 목적 | 명세 §11 | 골든 | DONE |
| REQ-CLS-20 | CB_ISSUE 핵심 숫자: 권면총액, 시총 대비 비율, 전환가액 | 명세 §11 | 골든 | DONE |
| REQ-CLS-21 | BUYBACK 핵심 숫자: 취득 예정 금액, 시총 대비 비율 | 명세 §11 | 골든 | DONE |
| REQ-CLS-22 | STOCK_CANCEL 핵심 숫자: 소각 금액, 주식수(보통주와 종류주를 따로, PLAN-88 D1) | 명세 §11 | 골든 | DONE |
| REQ-CLS-23 | BONUS_ISSUE 핵심 숫자: 1주당 배정 주식수 | 명세 §11 | 골든 | DONE |
| REQ-CLS-24 | SUPPLY_CONTRACT 핵심 숫자: 계약금액, 최근 매출액 대비 비율 | 명세 §11 | 골든 | DONE |
| REQ-CLS-25 | MAJOR_STAKE 핵심 숫자: 보유비율, 증감 비율(직전 비율이 없는 신규 보고는 비운다, PLAN-88 D2) | 명세 §11 | 골든 | DONE |
| REQ-CLS-26 | 시총 대비 비율 = 금액 / (접수일 전 가장 최근 종가 × 현재 상장주식수). 종가의 기준일을 함께 저장한다. 직전 거래일 종가는 다음 영업일 저녁에야 들어와(REQ-STAT-26) 적재된 것 중 최신 값을 쓴다 (PLAN-87 D4) | 명세 §11 | 단위 | DONE |
| REQ-CLS-27 | 쓸 종가가 없거나(신규 상장 등) 접수일보다 10일 넘게 오래됐으면 비율 없이 금액만 둔다 (PLAN-87 D4) | 명세 §11 | 단위 | DONE |
| REQ-CLS-28 | 원문 파싱은 `document.xml` ZIP의 표에서 값을 찾는다. 주요사항보고서와 지분공시(XML)는 칸의 `ACODE`, `AUNIT` 코드로, 거래소 공시(HTML)는 라벨 텍스트의 오른쪽 셀로 찾는다 (PRE-04, PLAN-84 D3) | 명세 §11 | 단위 | DONE |
| REQ-CLS-29 | 원문 숫자는 쉼표와 단위(원, %)를 지워 `BigDecimal`로 바꾼다 | 명세 §11 | 단위 | DONE |
| REQ-CLS-30 | 파싱 실패, 필수 숫자 누락, MIXED는 `confidence = UNCERTAIN` | 명세 §11 | 단위 | DONE |
| REQ-CLS-31 | UNCERTAIN 공시의 발송 메시지는 통계 블록을 생략하고 요약만 담는다 | 명세 §11 | 단위 | TODO |
| REQ-CLS-32 | 파싱 실패는 UNCERTAIN으로 흡수해 이벤트 체인을 끊지 않는다 | 명세 §11 | 통합 | DONE |
| REQ-CLS-33 | 원문 API 호출 실패는 예외로 올려 COLLECTED에 남기고 복구 경로를 탄다. CLASSIFIED 전이는 상세 호출 뒤에 한다(#87). 1차 유형은 원문을 부르기 전에 저장하고 단계는 COLLECTED로 둔다 (PLAN-87 D2) | 명세 §11 | 통합 | DONE |
| REQ-CLS-34 | UNCERTAIN 건은 `classify_review` 뷰로 모은다 | 명세 §11 | 저장소 | TODO |
| REQ-CLS-35 | 정정 공시는 분류하되 `DisclosureClassifiedEvent.notifiable = false` (`notify`는 `Object.notify()`와 겹쳐 이름을 바꿨다, PLAN-48) | 명세 §11 | 단위 | DONE |
| REQ-CLS-36 | 유형별 실제 공시 20건씩(총 140건) 골든셋에서 분류 정확도 95% 이상 | 명세 §11 | 골든 | TODO |
| REQ-CLS-37 | 분류 일정이 늦어지면 STOCK_CANCEL, BONUS_ISSUE, MAJOR_STAKE를 먼저 빼고 4종(유상증자, CB, 자사주, 공급계약)을 유지한다. 2026-11-14 적용: 4단계 상세 파서는 이 4종부터 구현한다. 구현 순서일 뿐이고 REQ-CLS-02의 7종, REQ-CLS-36과 REQ-SUM-15의 140건, 게이트 1 기준(1차 분류 7종 대상)은 그대로다 | 기획 §7, 명세 §2 | 수동 | TODO |
| REQ-CLS-38 | 원문 API 엔드포인트는 공식 문서의 것만, 원문의 코드와 라벨은 실제 응답으로 확인한 매핑표(PRE-05, `research/dart/RESULT.md`)에 있는 것만 쓴다. 코드는 공식 설명이 없어 전용 API 값과 대조했고, 대응 필드가 없는 것은 원문의 항목 이름으로 확인했다 (PLAN-84 D3) | 명세 §11 | 계약 | DONE |

### STAT 통계

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-STAT-01 | 통계는 알림 시점에 계산하지 않는다. 배치가 집계하고 실시간 경로는 `type_stat`을 조회만 한다 | 기획 §5, 명세 §10 | 수동 | WIP |
| REQ-STAT-02 | D0: 수집 시각이 거래일 15:30 미만이면 그날, 15:30 이상이거나 비거래일이면 다음 거래일 | 기획 §6, 명세 §10.2 | 단위 | DONE |
| REQ-STAT-03 | 백필 공시(수집 시각 없음)의 D0는 `rcept_dt`가 거래일이면 그날, 아니면 다음 거래일. 접수 시각을 모르므로 15:30 뒤에 나온 공시도 접수일이 D0다. 이 공시의 반응은 D+1에 나와 CAR(0,0)이 작게 잡히고, 실시간 수집분(REQ-STAT-02)과 기준이 다르다. `event_return`에 CAR(-1, +k)도 함께 저장하고, `type_stat`은 REQ-STAT-09 창으로만 집계한다 (OQ-11, PLAN-56, PLAN-57 D1) | 명세 §10.2 | 단위 | DONE |
| REQ-STAT-04 | D0는 `eventReturnJob`이 지수 일봉이 쌓인 뒤 확정한다 | 명세 §10.2 | 배치 | DONE |
| REQ-STAT-05 | 수익률은 수정종가 단순수익률 `P_t / P_{t-1} − 1` → REQ-STAT-37 (ADR-0008) | 명세 §10.3 | 단위 | 폐기 |
| REQ-STAT-06 | 기준 지수는 코스피 종목 코스피, 코스닥 종목 코스닥 | 명세 §10.3 | 단위 | DONE |
| REQ-STAT-07 | 추정 구간은 D−250부터 D−30까지(양 끝 포함) 거래일, OLS 시장모형 | 기획 §6, 명세 §10.3 | 단위 | DONE |
| REQ-STAT-08 | 추정 구간 유효 관측치가 120일 이상이면 시장모형, 120일 미만이면 시장조정모형과 `model = MARKET_ADJ` | 명세 §10.3 | 단위 | DONE |
| REQ-STAT-09 | 계산 창은 CAR(0,0), CAR(0,+1), CAR(0,+5), CAR(0,+20) | 명세 §10.3, 충돌 결정 | 단위 | DONE |
| REQ-STAT-10 | 창 안에 거래정지일(거래량 0)이 있거나 거래일인데 종목 행이 없으면(창 도중 폐지 등) 그 창은 null (PLAN-50 D5) | 명세 §10.3 | 단위 | DONE |
| REQ-STAT-11 | 같은 종목에 D−5부터 D+20까지(양 끝 포함) 자신 외의 중요 공시가 있으면 CONTAMINATED. 상대 공시의 날짜는 그 공시의 D0로 본다. 정정 공시는 표본 대상도 아니고 오염 판정에도 넣지 않는다 (PLAN-50 D2) | 명세 §10.3 | 단위 | DONE |
| REQ-STAT-12 | CONTAMINATED 사건은 집계에서 뺀다. 제외 사유가 있는 사건과 D+20까지 끝나지 않은(complete가 아닌) 사건도 뺀다 (PLAN-50 D4) | 명세 §10.3 | 저장소 | DONE |
| REQ-STAT-13 | D0 이후 데이터는 추정 구간, 필터, 표본 선택에 들어가지 않는다 | 명세 §10.3 | 단위 | DONE |
| REQ-STAT-14 | 표본에서 빠진 사건은 `excluded_reason`(CONTAMINATED, NO_PRICE, NO_ESTIMATION, DUPLICATE)을 남긴다. NO_ESTIMATION은 달력이 D−250까지 닿지 않을 때(수집 시작 전)만 쓴다. 같은 종목, 같은 유형, 같은 D0 공시가 여럿이면 접수번호가 가장 앞선 하나만 표본이고 나머지는 DUPLICATE (PLAN-50 D3, D5) | 명세 §10.3 | 배치 | DONE |
| REQ-STAT-15 | 집계 키는 (type_code, sub_type, market, window), market에 ALL 포함. 세부 유형 행의 표본은 상세가 CERTAIN인 사건만이고, 유형 전체(`-`) 행에는 UNCERTAIN과 상세가 없는 사건도 들어간다 (PLAN-89 D3) | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-16 | mean_car는 상, 하위 1% 윈저라이즈 후 평균 | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-17 | median_car는 윈저라이즈 없이 중앙값 | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-18 | win_rate는 CAR가 0보다 큰 사건의 비율 | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-19 | t_stat = 평균 / (표준편차 / √n), 웹 상세에만 표시 | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-20 | period_from, period_to는 표본 D0의 최소, 최대 | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-21 | 표본 30건 미만은 `visible = false`로 저장하고 발송, 웹에 노출하지 않는다. 30건이면 노출 | 기획 §6, 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-22 | 집계는 SQL 한 쿼리로 하고 `type_stat`에 upsert한다 | 명세 §10.4 | 저장소 | DONE |
| REQ-STAT-23 | 통계 조회는 Redis(키 `stat:v2:{type}:{sub}:{market}`, TTL 24시간. 저장하는 항목이 바뀌면 v 번호를 올려 옛 캐시를 읽지 않는다) → DB 순서. 행이 없는 키도 빈 목록으로 캐시한다. Redis 장애 때는 DB에서 읽고 캐시 쓰기를 건너뛴다 (PLAN-54 D2) | 명세 §10.6 | 통합 | DONE |
| REQ-STAT-24 | 시장별 표본이 30건 미만이면 ALL 통계로 대체하고 "전체 시장 기준"을 표시한다. 판정은 창마다 하고, ALL도 30건 미만이면 노출하지 않는다(REQ-STAT-21). 조회 결과에 대체 여부만 싣고 표시 문구는 발송, 웹에서 정한다 (PLAN-54 D1) | 명세 §10.6 | 단위 | DONE |
| REQ-STAT-25 | typeStatJob은 집계 후 Redis 통계 캐시를 무효화한다(`dailyStatJob`의 같은 스텝 포함). 무효화가 실패하면 스텝이 실패한다 (PLAN-54 D3) | 명세 §10.5 | 배치 | DONE |
| REQ-STAT-26 | dailyPriceJob은 평일 18:00에 전 평일분을 지수 → 전 종목 → 캘린더 순으로 적재한다. 포털은 기준일 다음 영업일 13시 이후에 올린다(포털 안내. 2026-12-23 18:45에 12-22분이 있고 12-23분은 없었다. 올라오는 시각 실측은 남았다, PLAN-70 D1). 캘린더는 지수 행이라(PLAN-46 D3) 지수는 먼저 조회하고 종목을 다 쓴 뒤 저장한다. 비거래일은 코스피 지수가 비어 종목 호출을 하지 않는다. 기준일을 끝으로 최근 평일 10개(설정값)를 다시 적재한다(PLAN-46 D5의 5개에서 늘림. 평일 공휴일이 이어지면 연휴 직전 거래일이 연휴 뒤에야 올라온다, 2026-12-23 사용자 결정 #70) | 명세 §10.5 | 배치 | TODO |
| REQ-STAT-27 | 매일 `dailyStatJob` 하나가 가격 적재 → 이벤트 수익률 → 유형 통계 스텝을 차례로 돌리고, 앞 스텝이 COMPLETED일 때만 다음 스텝을 돈다. 다시 돌리면 실패한 스텝부터 이어간다. `eventReturnJob`, `typeStatJob`은 백필, 재계산용으로 따로 둔다 (PLAN-50 D6) | 명세 §10.5 | 배치 | DONE |
| REQ-STAT-28 | 잡이 실패하면 관리자에게 잡 이름, 스텝, 예외 요약을 알린다 | 명세 §6.3, §10.5 | 배치 | DONE |
| REQ-STAT-29 | 배치 쓰기는 upsert라 같은 기준일로 다시 돌려도 결과 행과 값이 같다 | 명세 §10.5 | 배치 | DONE |
| REQ-STAT-30 | 배치 기준일은 `JobParameters`로 받는다 | 명세 §10.5 | 배치 | DONE |
| REQ-STAT-31 | 전 종목, 전 기간을 한 번에 메모리에 올리지 않는다(커서나 페이징 리더, 청크 크기는 설정값). 지수 일봉과 거래일 달력은 종목 수와 무관하게 하루 2행씩만 늘어 스텝 시작 때 전 기간을 한 번에 읽는다 (PLAN-50) | 명세 §10.5 | 수동 | DONE |
| REQ-STAT-32 | KIS 호출은 client의 RateLimiter(한도는 설정값)로 제한한다 → REQ-STAT-38 (ADR-0008) | 명세 §9 | 계약 | 폐기 |
| REQ-STAT-33 | KIS 접근 토큰은 Redis에 캐시하고 만료 전에 Redis 잠금으로 하나만 갱신한다. KIS를 서비스에 쓰지 않아 대상이 없다 (ADR-0008) | 명세 §9 | 통합 | 폐기 |
| REQ-STAT-34 | 초기 가격 적재는 중단 지점부터 재시작할 수 있다 | 명세 §9 | 배치 | DONE |
| REQ-STAT-35 | 무상증자 권리락일에 권리락 조정으로 생긴 −30% 이하 수익률이 없다. 실제 하한가(기준가 = 직전 종가)는 이상치가 아니다 (PLAN-50) | 명세 §9 | 배치 | DONE |
| REQ-STAT-36 | 같은 표본을 `research/`에서 독립 계산해 CAR 평균 차이 0.1%p 이내. 결과(2026-12-24, #57 새 D0 규칙): 로컬 백필 DB 기준일 2026-11-25에서 visible 키 84개(7유형 x 3시장 x 4창) 모두 차이 0.000000%p. 사건 68,784건의 D0, 시장, 모형, CAR 8개, complete가 모두 같고, 제외 사유만 894건이 다르다(DUPLICATE이면서 CONTAMINATED인 사건에 Java는 DUPLICATE, Python은 CONTAMINATED를 남긴다. REQ에 순서가 없고 둘 다 집계에서 빠진다). 실행: `research/stats/export.sh`, `python -m stats.run`, 결과 `research/stats/RESULT.md` (PLAN-52). 세부 유형(2027-01-01, #89): 유상증자, CB, 자사주의 세부 유형별 visible 키 68개도 차이 0.000000%p이고, 유형 전체 84개 값은 그대로다. 실제 주가 변화(2027-01-01, #98): 키 152개의 평균 차이 0.000000%p, 중앙값, 0보다 큰 비율, 구간별 건수가 모두 같고, CAR 집계 164행도 재계산 전과 같다 | 기획 §10, 명세 §10 | 교차검증 | DONE |
| REQ-STAT-37 | 일별 수익률은 주식시세정보의 `clpr`(종가)와 `vs`(전일대비)로 `종가 / (종가 − 전일대비) − 1`. 포털 값은 KRX 일별매매정보와 같다(#70). KRX 값으로 확인한 결과(2026-11-24, #41): 2021년 유가, 코스닥 603,794행 모두 `FLUC_RT`가 `전일대비 / (종가 − 전일대비)`와 맞는다(허용 0.006%p). 분할, 유무상증자, 유상증자 권리락 표본에서 기준가는 이론 조정가를 호가단위로 맞춘 값이다(카카오 2021-04-15 5:1 분할 기준가 112,000원, 이론 111,600원. 씨에스윈드 2021-02-08 유무상증자 비율 1.9988, 대한항공 2021-01-25 유상증자 1.2897. 기업 행위는 DART 주요사항보고서로 확인). 기준가가 다시 정해지는 날과 정지 뒤 재상장일(정지를 거친 분할 포함)은 REQ-STAT-39 | ADR-0008 | 단위 | DONE |
| REQ-STAT-38 | 가격 출처 호출은 client의 RateLimiter와 하루 호출 수 상한(설정값, 포털 하루 10,000건 안)으로 제한한다. 거래일 하루는 유가, 코스닥 시세와 코스피, 코스닥 지수 4건, 비거래일은 1건이다. 2020-10-01부터의 백필은 약 6,200건으로 하루 상한 안이다(#70). 구현(#44): 상한 기본값 9,000(research 몫을 남김), KST 날짜별 Redis 카운터, 재시도도 호출 수에 넣는다, Redis 장애 때는 허용 | ADR-0008 | 계약 | DONE |
| REQ-STAT-39 | 기준가가 다시 정해진 날의 일별 수익률은 null이다: 직전 거래일에 그 종목 행이 없는 날(신규 상장, 코넥스에서 이전한 첫날), 기준가(종가 − 전일대비)가 직전 거래일 종가와 다르고 직전 거래일 거래량이 0인 날(감자, 병합, 인적분할, 정지를 거친 분할 등 정지 뒤 재상장. 카카오 2021-04-15 분할도 04-12~14 정지 뒤라 null. 이론 조정가인 분할까지 빠지는 과잉 제외는 감수한다). 계산 창에 있으면 그 창은 null(REQ-STAT-10과 같게), 추정 구간에서는 그 관측치만 뺀다. 근거(#41): 아시아나항공 2021-01-15 3:1 감자 재상장의 이론가 12,630원, 기준가 18,000원(시초가). F&F홀딩스 2021-05-21 인적분할 재상장은 기준가 90,000원(시초가)에서 −30%. 상장 첫날 기준가는 2023-06-26 전 시초가(LG에너지솔루션), 뒤 공모가(두산로보틱스). 2021년 유가, 코스닥에서 정지 뒤 조정일 144건, 상장 첫날 130건. 코스닥→유가 이전 첫날은 기준가가 전일 종가라 해당하지 않는다(엘앤에프 2024-01-29) | 사용자 결정 2026-11-24 (#41) | 단위 | DONE |
| REQ-STAT-40 | 공시 당시 시장은 D0 거래일 `daily_price.market`이다. D0 행이 없으면(상장 전, 폐지 뒤, 코넥스 시절) NO_PRICE로 뺀다. 기준 지수(REQ-STAT-06)는 D0 시장의 지수를 추정 구간과 계산 창 전체에 쓴다(추정 구간 중 코스닥→유가 이전 종목 포함). DART `corp_cls`는 쓰지 않는다 (OQ-22 해결) | 사용자 결정 2026-11-24 (#41) | 단위 | DONE |
| REQ-STAT-41 | 실제 주가 변화는 창 안 거래일의 일별 수익률(REQ-STAT-37)을 곱해 낸다: RET(0,+k) = Π(1 + r_t) − 1, t는 D0부터 D+k. 공시 전 마지막 종가(D−1) 대비 D+k 종가의 변화이고 시장은 빼지 않는다. 창은 REQ-STAT-09와 같고, 그 창의 CAR가 null이면 같이 null이다. 곱셈 오차로 정확히 0%, −5%인 값이 구간 경계를 넘지 않게 소수 12자리로 맞춘다(#98). `event_return`에 CAR와 함께 저장한다 | 사용자 결정 2027-01-01 (#97) | 단위 | DONE |
| REQ-STAT-42 | `type_stat`은 CAR와 실제 주가 변화를 각각 집계한다: 평균(REQ-STAT-16과 같은 윈저라이즈), 중앙값, 0보다 큰 비율, 구간별 건수. 구간은 8개로 −15% 미만, −15 이상 −10 미만, −10 이상 −5 미만, −5 이상 0 미만, 0 이상 5 미만, 5 이상 10 미만, 10 이상 15 미만, 15% 이상이다. 구간 건수는 윈저라이즈하지 않은 값으로 세고 합은 sample_n과 같다. 두 값의 표본은 같다 | 사용자 결정 2027-01-01 (#97) | 저장소 | DONE |

### SUM 요약

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-SUM-01 | 숫자 줄은 파서 값으로 템플릿이 만들고, LLM은 headline(25자)과 reason(60자) 문장만 JSON으로 만든다 | 기획 §9, 명세 §12, 충돌 결정 | 단위 | TODO |
| REQ-SUM-02 | 요약 대상은 채널 발송 대상과 관심종목 사용자가 있는 공시. 그 밖은 요약 없이 COMPLETED | 명세 §12 | 통합 | TODO |
| REQ-SUM-03 | 원문은 앞 4,000자만 보내고 파싱 값을 확정 사실로 함께 넣는다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-04 | JSON으로 파싱할 수 없거나 두 필드 중 하나라도 없으면 폴백 | 명세 §12 | 단위 | TODO |
| REQ-SUM-05 | headline, reason이 길이 제한을 넘으면 잘라낸다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-06 | 금지어(허용 복합어를 먼저 제거)가 있으면 폴백하고 로그를 남긴다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-07 | 출력 숫자가 확정 값에 없으면 폴백하고 로그를 남긴다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-08 | 숫자 비교 전 단위를 정규화한다(쉼표, 억, 조, 만, %) (OQ-15) | 명세 §12 | 단위 | TODO |
| REQ-SUM-09 | LLM 응답 대기는 5초에서 끊고, 넘으면 폴백 문장으로 발송 경로를 잇는다 | 명세 §12, 충돌 결정 | 단위 | TODO |
| REQ-SUM-10 | 유형별 폴백 템플릿은 `src/main/resources/templates/fallback.yml` | 명세 §12 | 단위 | TODO |
| REQ-SUM-11 | 월 토큰 사용량을 Redis 카운터(`llm:cost:{yyyyMM}`)에 더한다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-12 | 월 사용량이 설정 한도를 넘으면 client가 서킷을 열어 폴백만 쓴다 | 명세 §12 | 단위 | TODO |
| REQ-SUM-13 | 모델은 Spring AI `ChatClient` 설정으로 바꾼다 | 명세 §12 | 수동 | TODO |
| REQ-SUM-14 | 로컬과 테스트는 가짜 요약 구현(`bayes.llm.provider=fake`)을 쓴다 | 명세 §12 | 통합 | TODO |
| REQ-SUM-15 | 골든셋 140건 중 요약 검증 실패율 10% 이하 | 명세 §12 | 골든 | TODO |

### DIS 면책

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-DIS-01 | SHORT 문구: "※ 과거 통계와 공시 사실이며 투자 권유가 아닙니다. 투자 판단과 책임은 본인에게 있습니다." | 기획 §4 F8, 명세 v1 §9.4, 충돌 결정 | 단위 | DONE |
| REQ-DIS-02 | LONG 문구는 웹 하단과 `/disclaimer` 페이지에 쓴다 (OQ-14) | 명세 §12.1 | 수동 | TODO |
| REQ-DIS-03 | 통계 고지 문구 `Disclaimer.STAT_NOTICE`: "과거 결과는 미래 수익을 보장하지 않습니다" | 명세 v1 §9.4, 명세 §12.1 | 단위 | DONE |
| REQ-DIS-04 | 면책과 고지 문구는 common의 `Disclaimer` 상수 한 곳에서 관리하고 문장을 복사하지 않는다 | 명세 §12.1 | 센서(`check-compliance.sh`) + 단위 | DONE |
| REQ-DIS-05 | 채널과 개인 공시 알림 메시지는 SHORT로 끝난다. `/start`, `/help`, 오류 안내, 관리자 봇 알림은 대상이 아니다 | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-06 | 웹 모든 페이지 푸터에 SHORT와 `/disclaimer` 링크 | 명세 §12.1 | 통합 | TODO |
| REQ-DIS-07 | 통계 블록 바로 아래 `Disclaimer.STAT_NOTICE`를 붙인다(메시지, 웹) | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-08 | API 응답 `meta.disclaimer`에 SHORT를 응답 래퍼가 자동으로 넣는다 | 명세 §12.1, §14.3 | 통합 | DONE |
| REQ-DIS-09 | `/start` 첫 메시지에 LONG을 보낸다 | 명세 §12.1 | 단위 | TODO |
| REQ-DIS-10 | 금지어 목록은 `forbidden-words.txt` 하나이고 요약 검증기와 빌드 테스트가 함께 쓴다 | 명세 §12 | 단위 | TODO |
| REQ-DIS-11 | 템플릿, 프롬프트, 메시지 파일 전체를 빌드 시 금지어로 검사한다 | 명세 §12 | 단위 | TODO |
| REQ-DIS-12 | 금지어 검사는 본문에만 하고 면책은 검사 통과 후 붙인다 (OQ-10 해결) | 명세 §12 | 단위 | TODO |
| REQ-DIS-13 | 통계 표현은 방향을 단정하지 않는 중립 표현을 쓴다("상승 비율" 대신 "양(+)인 비율"). 이미 일어난 일을 센 분포의 제목에는 "하락", "상승"을 쓸 수 있다 | 명세 §12.1, 충돌 결정, 사용자 결정 2027-01-01 (#97) | 단위 | TODO |
| REQ-DIS-14 | 채널 설명에 면책 문구를 고정한다 | 명세 §13.4 | 수동 | TODO |
| REQ-DIS-15 | 프론트엔드는 면책, 고지 문장을 코드에 두지 않고 API가 내려준 값만 쓴다. SHORT는 `meta.disclaimer`로 받고 LONG과 통계 고지도 API로 받는다. 면책, 고지 값을 받지 못하면 통계 블록을 그리지 않는다 (ADR-0009) | ADR-0009 | 센서(`check-compliance.sh`) + 단위 | TODO |
| REQ-DIS-16 | `frontend/src`의 화면 코드와 문구 파일(`ts`, `tsx`, `js`, `jsx`, `md`, `mdx`, `json`)을 `forbidden-words.txt`로 검사한다. 코드 파일은 줄 전체 `//` 주석과 블록 주석만 빼고(줄 끝 `//` 주석은 검사한다), `md`, `mdx`, `json`은 줄 전체를 본다. 테스트 파일은 뺀다 (ADR-0009) | ADR-0009 | 센서(`check-compliance.sh`) | DONE |

### SND 발송

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-SND-01 | 채널 발송 대상은 `is_important = true`이고 정정이 아닌 공시 | 명세 §13.1 | 단위 | TODO |
| REQ-SND-02 | 개인 발송 대상은 관심종목 AND 알림 켜짐 AND 방해금지 시간 아님 (OQ-13) | 명세 §13.1 | 단위 | TODO |
| REQ-SND-03 | 관심종목이면 중요 여부와 무관하게 모든 유형(OTHER 포함)을 개인 발송한다 | 명세 §13.1 | 단위 | TODO |
| REQ-SND-04 | 메시지는 조립 후 Redis Stream `notify:outbound`(소비자 그룹 `senders`)에 적재하고, 적재가 끝나면 COMPLETED → REQ-SND-29 | 명세 §13 | 통합 | 폐기 |
| REQ-SND-05 | 워커는 단일 스레드 `XREADGROUP BLOCK 2000`으로 읽고, 성공 또는 영구 실패 후 `XACK` → REQ-SND-30 | 명세 §13.2 | 통합 | 폐기 |
| REQ-SND-06 | 메시지 단위 예외로 소비 루프가 멈추지 않는다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-07 | 서버 시작 시 `XPENDING`의 미확인 메시지를 다시 처리한다 → REQ-SND-32 | 명세 §13.2 | 통합 | 폐기 |
| REQ-SND-08 | 전역 토큰 버킷은 초당 25건 | 명세 §13.2 | 단위 | TODO |
| REQ-SND-09 | 채팅별 토큰 버킷은 1초당 1건 | 명세 §13.2 | 단위 | TODO |
| REQ-SND-10 | 채널 토큰 버킷은 분당 20건 | 명세 §13.2 | 단위 | TODO |
| REQ-SND-11 | 토큰 버킷은 Redis Lua 스크립트로 원자 처리한다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-12 | 토큰이 없으면 지연 큐(`notify:delayed` ZSET, score = 재시도 시각)로 옮기고 다음 메시지를 처리한다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-13 | 1초마다 만기된 지연 메시지를 `notify.outbound`에 다시 발행하고, 브로커 확인 뒤 지연 큐에서 지운다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-14 | `send_log`에 UNIQUE(rcept_no, destination_type, chat_id)를 두고 전송 전 `SENDING`을 먼저 기록한다 | 명세 §13.3 | 저장소 | TODO |
| REQ-SND-15 | 기록이 충돌하고 기존 상태가 SENT, FAILED, BLOCKED면 보내지 않고 오프셋을 커밋한다 | 명세 §13.3 | 통합 | TODO |
| REQ-SND-16 | 기록이 충돌하고 기존 상태가 SENDING이면 다시 보내고 `attempt_count`를 올린다 | 명세 §13.3 | 통합 | TODO |
| REQ-SND-17 | 전송 성공 시 `status = SENT`, `sent_at`, `latency_ms`(= sent_at − first_seen_at)를 기록한다 | 명세 §13.3 | 통합 | TODO |
| REQ-SND-18 | EXTERNAL_RATE_LIMITED면 retryAfter 뒤로 지연 큐에 넣고 전역 버킷도 그만큼 멈춘다 | 명세 §13.3 | 통합 | TODO |
| REQ-SND-19 | RECIPIENT_BLOCKED면 `status = BLOCKED`, `subscriber.active = false`, 재시도 안 함 | 명세 §13.3 | 통합 | TODO |
| REQ-SND-20 | EXTERNAL_BAD_RESPONSE면 `status = FAILED`, 관리자 알림, 재시도 안 함 | 명세 §13.3 | 통합 | TODO |
| REQ-SND-21 | EXTERNAL_UNAVAILABLE이 client 백오프 3회 후에도 나면 지연 큐로 한 번 더, 그다음 FAILED와 DLT | 명세 §13.3 | 통합 | TODO |
| REQ-SND-22 | `parse_mode=HTML`이고 회사명, 요약 등 외부 문자열의 `<`, `>`, `&`를 이스케이프한다 | 명세 §12.1 | 단위 | TODO |
| REQ-SND-23 | 링크 미리보기를 끈다 | 명세 §12.1 | 단위 | TODO |
| REQ-SND-24 | 메시지 첫 줄은 `[유형] 회사명 (시장)`, 다음 줄은 파서 값의 사실 줄 | 기획 §4, 명세 §12.1 | 단위 | TODO |
| REQ-SND-25 | 통계 블록은 표본 수, 기간, 5일 뒤 실제 주가 변화(REQ-STAT-41)의 평균, 중앙값, 양(+)인 비율. ALL 통계로 대체했으면 "전체 시장 기준"을 함께 보인다 (REQ-STAT-24, PLAN-54) | 기획 §4, 명세 §12.1, 사용자 결정 2027-01-01 (#97) | 단위 | TODO |
| REQ-SND-26 | 메시지 끝에 상세, 원문 링크와 SHORT | 명세 §12.1 | 단위 | TODO |
| REQ-SND-27 | 사용자 1,000명 발송 부하 테스트에서 429 없이 끝나고 소요 시간을 기록한다 | 기획 §7, 명세 §13 | 수동 | TODO |
| REQ-SND-28 | app-server 또는 app-sender를 강제 종료한 뒤 재시작해도 미발송 메시지가 빠짐없이 전송되고, 중복은 SENDING 상태였던 건에서만 생긴다. 호스트 장애는 범위 밖 | 명세 §13 | 통합 | TODO |
| REQ-SND-29 | app-server는 수신자별 메시지를 DB 트랜잭션 밖에서 Kafka `notify.outbound`(키 chatId, Avro, Schema Registry `FULL_TRANSITIVE`)에 발행하고, 모두 브로커 확인(`acks=all`)을 받으면 새 트랜잭션에서 COMPLETED (ADR-0005) | 명세 §13 | 통합 | TODO |
| REQ-SND-30 | app-sender는 단일 스레드 소비자(수동 커밋)로 읽고, 성공, 영구 실패, 지연 큐 이동 중 하나로 처리가 끝난 뒤 오프셋을 커밋한다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-31 | 역직렬화 실패와 재시도를 소진한 메시지만 `notify.outbound.dlt`로 보내고 오프셋을 커밋한다. BLOCKED, BAD_RESPONSE는 `send_log` 기록만 한다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-32 | app-sender가 재시작하면 커밋되지 않은 오프셋부터 다시 처리한다 | 명세 §13.2 | 통합 | TODO |
| REQ-SND-33 | 지연 큐 항목은 persistence가 JSON으로 저장한다 (Avro 타입을 쓰지 않는다) | 명세 §13.2 | 저장소 | TODO |
| REQ-SND-34 | 브로커 발행 실패는 재시도 횟수를 올리지 않고, 정체 건은 복구 대상 나이 상한으로 끊는다 (OQ-12) | 명세 §13 | 통합 | TODO |
| REQ-SND-35 | 발송 메시지 필드는 rceptNo, destinationType(CHANNEL, USER), chatId, 렌더링된 본문, firstSeenAt, retryAttempt | 명세 §13.2 | 단위 | TODO |
| REQ-SND-36 | app-sender는 전용 DB 계정으로 접속하고 권한은 `send_log` SELECT, INSERT, UPDATE와 `subscriber`의 SELECT(id, chat_id, active), UPDATE(active)뿐이다 | 명세 §13.3 | 수동 | TODO |
| REQ-SND-37 | 생산자, 소비자, DLT 처리 로그에는 메시지 본문을 남기지 않는다 | 명세 §13.3 | 단위 | TODO |

### BOT 개인 봇

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-BOT-01 | `/start`: subscriber를 만들고 안내와 LONG을 보낸다. 다시 실행하면 재활성화 | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-02 | `/add {종목코드 또는 종목명}`: 관심종목 추가 | 기획 §4 F6, 명세 §13.5 | 통합 | TODO |
| REQ-BOT-03 | 관심종목은 최대 5개, 넘으면 WATCHLIST_LIMIT_EXCEEDED 안내 | 명세 §13.5 | 단위 | TODO |
| REQ-BOT-04 | 관심종목은 코스피, 코스닥 종목만 | 명세 §13.5 | 단위 | TODO |
| REQ-BOT-05 | `/remove {종목코드}`: 관심종목 삭제 | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-06 | `/list`: 관심종목과 종목별 최근 공시 1건 | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-07 | `/quiet {시작}-{끝}`: 방해금지 시간(시 단위) 설정 (OQ-13) | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-08 | `/stop`: 알림 중지(`active = false`, `stopped_at`) | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-09 | `/help`: 명령 목록 | 명세 §13.5 | 단위 | TODO |
| REQ-BOT-10 | 명령어 외 자유 텍스트에는 /help 안내만 돌려주고 1:1 질의응답을 하지 않는다 | 기획 §2, 명세 §13.5 | 단위 | TODO |
| REQ-BOT-11 | /stop 후 30일이 지난 subscriber는 배치로 삭제한다 | 명세 §13.5, §15.2 | 배치 | TODO |
| REQ-BOT-12 | 운영은 Webhook(`POST /telegram/webhook`, app-server), 로컬은 롱 폴링 (OQ-07) | 명세 §13.5 | 통합 | TODO |
| REQ-BOT-13 | Webhook은 `secret_token` 헤더가 맞지 않으면 401 | 명세 §6.3 | 통합 | TODO |
| REQ-BOT-14 | Webhook은 처리 중 예외에도 기록 후 200을 돌려준다 | 명세 §6.3 | 통합 | TODO |
| REQ-BOT-15 | 같은 `update_id`는 24시간 안에 두 번 처리하지 않는다 | 명세 §6.3 | 통합 | TODO |
| REQ-BOT-16 | 종목명 검색은 `stock_master` 앞부분 일치 3개까지 인라인 키보드로 보여준다 | 명세 §13.5 | 저장소 | TODO |
| REQ-BOT-17 | 봇 응답 문구는 `messages*.properties`에 두고 금지어 검사를 받는다 | 명세 §13.5 | 단위 | TODO |
| REQ-BOT-18 | BOT-\* 오류 코드는 해당 안내 문구로 응답한다 | 명세 §6.3 | 단위 | TODO |
| REQ-BOT-19 | BOT-\* 외 오류는 일반 오류 안내로 응답한다 | 명세 §6.3 | 단위 | TODO |

### WEB 웹

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-WEB-01 | Thymeleaf + htmx + Chart.js 서버 렌더링, 로그인 없는 읽기 전용 → REQ-WEB-29 (ADR-0009) | 기획 §5, 명세 §14 | 수동 | 폐기 |
| REQ-WEB-02 | 쓰기 엔드포인트(POST, PUT, DELETE)를 만들지 않는다. 텔레그램 Webhook은 웹 모듈 밖 | 명세 §14 | 통합 | DONE |
| REQ-WEB-03 | `/`: 오늘의 중요 공시 목록(최신순, htmx로 30초마다 새 항목만 추가), 캐시 30초 → REQ-WEB-30 (ADR-0009) | 명세 §14.1 | 통합 | 폐기 |
| REQ-WEB-04 | `/d/{rceptNo}`: 요약, 핵심 숫자, 유형 통계(REQ-WEB-39), 원문 링크, 정정 표시, 캐시 5분(통계를 읽지 못했거나 원문을 읽는 중인 화면은 다시 열 때 새로 부른다, PLAN-102). 분포는 구간별 건수를 가로 막대 표로 보인다. 개별 표본은 보이지 않는다(REQ-DATA-09). 유형 통계를 ALL 통계로 대체했으면 "전체 시장 기준"을 함께 보인다 (REQ-STAT-24, PLAN-54) | 명세 §14.1, ADR-0008, 사용자 결정 2026-12-23 (#75), 2027-01-01 (#97) | 통합 | TODO |
| REQ-WEB-05 | `/stats`: 공시 유형마다 한 줄씩 실제 주가 변화(REQ-STAT-41)의 평균, 중앙값과 공시 건수를 보인다. 유상증자, 전환사채, 자기주식 취득은 세부 유형으로 나눈다. 시장(전체, 코스피, 코스닥)과 기간(당일, 1일, 5일, 20일 뒤)을 고르고, 처음에는 전체와 5일 뒤다. 시장별 표본이 30건 미만이면 전체 시장 통계로 대신하고 "전체 시장 기준"을 함께 보인다(REQ-STAT-24). 전체 시장에서 한 기간이라도 30건 미만인 유형은 보이지 않는다(REQ-STAT-21). 보일 유형이 없거나 통계를 불러오지 못하면 그렇다고 알린다. PC는 오른쪽에 고른 유형의 기간 막대(REQ-WEB-41)를 함께 보이고, 왼쪽을 내려도 따라온다. 휴대폰은 유형을 누르면 `/stats/{type}`으로 간다. 표본 기간, 계산 방법(휴대폰은 `/stats/{type}`에서 보인다), 캐시 1시간 | 명세 §14.1, 사용자 결정 2027-01-02 (#116) | 통합 | DONE |
| REQ-WEB-06 | `/stats/{type}`: D0～D+20 평균, 중앙값 CAR 곡선, 표본 기간, 방법론과 한계, 캐시 1시간 → REQ-WEB-31 (ADR-0009) | 명세 §14.1 | 통합 | 폐기 |
| REQ-WEB-07 | `/c/{stockCode}`: 종목별 공시 이력과 각 공시의 사후 CAR, 캐시 10분 → REQ-WEB-28 (ADR-0008) | 명세 §14.1 | 통합 | 폐기 |
| REQ-WEB-08 | `/about/method`: 계산 방법, 생존 편향 한계, 과거 공시는 접수 시각을 몰라 장 마감 뒤에 나온 공시도 접수일을 당일로 센다는 한계(REQ-STAT-03, #116), 제외 사유별 건수, 목록과 하루 그래프의 시각이 수집 시각이라는 설명(PLAN-72 D3), 캐시 1일 | 명세 §9, §14.1 | 통합 | TODO |
| REQ-WEB-09 | `/terms`, `/disclaimer`: 이용약관, 면책, 캐시 1일 | 명세 §14.1 | 통합 | TODO |
| REQ-WEB-10 | `/actuator/health`는 외부에 공개하지 않는다(리버스 프록시 차단) | 명세 §14.1 | 수동 | TODO |
| REQ-WEB-11 | 공시 상세 URL은 rcept_no를 그대로 쓰고 원문 링크는 `dart.fss.or.kr/dsaf001/main.do?rcpNo={rceptNo}` | 명세 §14.1 | 단위 | TODO |
| REQ-WEB-12 | rceptNo는 14자리 숫자만 허용하고 어긋나면 404 | 명세 §14.2 | 통합 | DONE |
| REQ-WEB-13 | stockCode는 6자리 숫자만 허용하고 어긋나면 404 | 명세 §14.2 | 통합 | TODO |
| REQ-WEB-14 | 외부 문자열은 `th:text`로만 출력한다. `th:utext` 금지 → REQ-WEB-32 (ADR-0009) | 명세 §14.2 | 단위 | 폐기 |
| REQ-WEB-15 | 컨트롤러 → QueryService → 화면 전용 View record. 엔티티를 템플릿이나 JSON에 넘기지 않는다 | 명세 §14.2 | 아키텍처 | TODO |
| REQ-WEB-16 | 차트로 보여주는 숫자는 표로도 제공한다 | 명세 §14.2 | 수동 | TODO |
| REQ-WEB-17 | 응답은 `Cache-Control: public, max-age`로 리버스 프록시가 캐시한다. 곧 바뀔 상세 응답(REQ-WEB-22)만 `no-store`다 | 명세 §14.2 | 통합 | DONE |
| REQ-WEB-18 | 애플리케이션은 Caffeine으로 조회 결과를 캐시한다 | 명세 §14.2 | 통합 | TODO |
| REQ-WEB-19 | 상세 페이지 title은 `{회사명} {유형} 공시 요약`, description은 핵심 숫자 한 줄 | 명세 §14.2 | 통합 | WIP |
| REQ-WEB-20 | `sitemap.xml`을 매일 생성한다 | 명세 §14.2 | 단위 | TODO |
| REQ-WEB-21 | `GET /api/disclosures?date=&important=`: 공시 목록 | 명세 §14.3 | 통합 | DONE |
| REQ-WEB-22 | `GET /api/disclosures/{rceptNo}`: 공시 상세 + 통계. 없는 공시와 상세를 다루지 않는 공시(OTHER, 분류 전)는 404 (PLAN-97 D9). 캐시 5분. 통계를 읽지 못했거나 처리 단계가 COLLECTED면 `no-store` (PLAN-102 D1) | 명세 §14.3 | 통합 | DONE |
| REQ-WEB-23 | `GET /api/stats/{type}/curve?sub=&market=`: D0～D+20 평균, 중앙값 CAR 배열 → REQ-WEB-33 (ADR-0009) | 명세 §14.3 | 통합 | 폐기 |
| REQ-WEB-24 | API 성공 응답은 `{ data, meta: { asOf, disclaimer } }` | 명세 §14.3 | 통합 | DONE |
| REQ-WEB-25 | 외부 공개 전까지 API는 같은 출처에서만 호출되게 CORS를 막는다 | 명세 §14.3 | 통합 | DONE |
| REQ-WEB-26 | 공시 발생 후 1분 안에 상세 페이지를 조회할 수 있다 | 명세 §14 | 통합 | TODO |
| REQ-WEB-27 | Lighthouse 모바일 성능 80점 이상 | 명세 §14 | 수동 | TODO |
| REQ-WEB-28 | `/c/{stockCode}`: 종목별 공시 이력과 각 공시 유형의 통계 링크. 공시별 사후 수익률은 보이지 않는다, 캐시 10분 | 명세 §14.1, ADR-0008 | 통합 | TODO |
| REQ-WEB-29 | 웹 화면은 `frontend/`의 Next.js(App Router, TypeScript)로 만들고 Vercel에 배포한다. 로그인 없는 읽기 전용이고, 페이지는 서버에서 API를 불러 렌더링하며 재검증 주기는 각 라우트의 캐시 시간을 따른다. Spring은 JSON API만 제공한다 (ADR-0009) | ADR-0009 | 수동 | TODO |
| REQ-WEB-30 | `/`: 오늘의 중요 공시 목록(최신순, 30초마다 같은 출처 API를 다시 불러 새 항목만 추가), 캐시 30초 (ADR-0009) | 명세 §14.1, ADR-0009 | 단위 | DONE |
| REQ-WEB-31 | `/stats/{type}`: D0, D+1, D+5, D+20의 실제 주가 변화(REQ-STAT-41) 평균, 중앙값을 직선과 점 표시로 잇는 곡선. 네 창이 모두 노출되고(REQ-STAT-21) 같은 기준(모두 시장별이거나 모두 ALL, REQ-STAT-24)일 때만 곡선을 그리고, 아니면 표만 보인다. ALL로 대체한 창은 곡선과 표에서 창마다 "전체 시장 기준"을 함께 보인다(REQ-STAT-24). x축은 거래일에 비례하고 눈금은 D0, D+1, D+5, D+20만 둔다. 보간해 매끄럽게 하거나 D+20 뒤로 늘이지 않는다. 표본 기간, 방법론과 한계, 캐시 1시간 → REQ-WEB-41 (#116) | 명세 §14.1, ADR-0009, 사용자 결정 2027-01-01 (#97) | 단위 | 폐기 |
| REQ-WEB-32 | 외부 문자열은 JSX 텍스트 바인딩으로만 출력한다. `dangerouslySetInnerHTML` 금지(ESLint `react/no-danger`) (ADR-0009) | 명세 §14.2, ADR-0009 | 단위 | DONE |
| REQ-WEB-33 | `GET /api/stats/{type}/curve?sub=&market=`: D0, D+1, D+5, D+20의 실제 주가 변화(REQ-STAT-41) 평균, 중앙값 배열과 창마다 노출 여부, ALL 대체 여부 → REQ-WEB-42 (#116) | 명세 §14.3, ADR-0009, 사용자 결정 2027-01-01 (#97) | 통합 | 폐기 |
| REQ-WEB-34 | API는 숫자를 원값과 표시 문자열로 함께 내려준다(`meanCar`, `meanCarText`). 표시 문자열은 백엔드 포맷터 하나가 만든다. 프론트는 원값을 차트 좌표에만 쓰고, 보이는 숫자(점 라벨, 툴팁, 표)는 표시 문자열을 그대로 쓴다. 예외로 목록 화면의 건수(유형 탭, 하루 그래프)는 프론트가 보이는 목록의 공시를 센다(PLAN-72 D9). 차트에 숫자 축 눈금을 두지 않는다 (ADR-0009, OQ-15) | ADR-0009 | 통합 | DONE |
| REQ-WEB-35 | 프론트 목업 데이터는 `frontend/src/mocks/`에만 두고 테스트와 로컬 목업 서버에서만 쓴다. 화면 코드가 목업을 불러오면 운영 빌드가 실패한다 (ADR-0009, 절대 규칙 C) | ADR-0009, #66 | 단위 | DONE |
| REQ-WEB-36 | `/` 유형 탭: "전체"와 오늘 목록에 있는 유형별 건수를 보이고, 고른 유형의 공시만 목록에 보인다. 새 공시가 들어오면 건수도 바뀐다 | #72, PLAN-72 | 단위 | DONE |
| REQ-WEB-37 | `/` 하루 그래프: 오늘 목록의 공시를 수집 시각에 따라 30분 칸에 점으로 쌓는다(점 하나가 1건). 유형을 고르면 그 유형의 점만 진하게 보인다. 축은 08~19시이고, 그 밖에 수집된 공시가 있는 날만 한 시간 단위로 앞뒤를 늘린다(PLAN-72 D10). 수집 시각이 없는 공시는 목록에만 보인다. 칸을 가리키거나 누르면 시간대와 건수를 보인다. 같은 내용을 목록이 글자로 준다(REQ-WEB-16) | #72, PLAN-72 | 단위 | DONE |
| REQ-WEB-38 | `/` 공시가 없는 날: 주말과 공휴일이면 이유(휴일 이름이나 요일)와 다음 접수일을, 언제나 다가오는 휴장일 5개와 달력을 보인다. 달력은 이번 달에서 시작해 올해 1월부터 다음 해 12월까지(휴일 자료가 있는 해까지) 넘길 수 있고, 연도와 월, 그 달 평일 휴장일의 날짜와 이름을 보인다(오늘이 공휴일이면 그 이름은 이유로만 보인다). 연말 휴장일은 시장만 쉬므로 이유로 쓰지 않는다. 평일이면 이유를 단정하지 않는다. 주말과 겹친 공휴일은 그날의 이유로만 쓴다. 휴일 자료가 없으면 안내 한 줄만 보인다. 자료는 `GET /api/closures?date=`(캐시 5분)로 받는다(PLAN-81) | 사용자 결정 2026-12-24 (#81) | 단위 | DONE |
| REQ-WEB-39 | `/d/{rceptNo}` 통계 구역: 기본은 실제 주가 변화(REQ-STAT-41)와 5일 뒤다. 기간은 당일, 1일, 5일, 20일 뒤 중에서 고르고, "시장 대비"를 켜면 CAR로 바꾼다. 평균, 중앙값, 양(+)인 비율, 분포, 표본 수와 기간이 함께 바뀐다. 분포 막대의 길이는 네 기간과 시장 대비를 통틀어 가장 많은 건수에 맞추고, 0건이면 그리지 않는다(#117). 표시 단위는 주가 변화 %, 시장 대비 %p다. 세부 유형의 표본이 30건 미만이면 유형 전체 통계로 대신하지 않고 이유를 보인다. 판정은 기간마다 한다. 세부 유형 통계가 없는 유형(대량보유, 주식 소각, 무상증자, 공급계약)은 유형 전체 통계를 보이고, 원문을 읽지 못했어도 보인다 (PLAN-97 D3) | 사용자 결정 2027-01-01 (#97), 2027-01-02 (#117) | 단위 | DONE |
| REQ-WEB-40 | `/d/{rceptNo}`를 보일 수 없을 때: 없는 공시(404)는 안내와 오늘의 주요 공시 목록을 보이고, 목록이 없거나 불러오지 못하면 목록으로 가는 줄을 보인다. 상세를 불러오지 못하면 DART 원문과 목록으로 가는 줄을 보인다. 통계는 보이지 않는다 | 사용자 결정 2027-01-01 (#97) | 단위 | DONE |
| REQ-WEB-41 | `/stats/{type}`: 당일, 1일, 5일, 20일 뒤의 실제 주가 변화(REQ-STAT-41) 평균, 중앙값을 0%에서 좌우로 뻗는 막대와 숫자로 보인다. 막대 길이는 모든 유형, 시장, 기간을 통틀어 한 눈금에 맞춘다. 네 기간이 모두 노출되고(REQ-STAT-21) 같은 기준(모두 시장별이거나 모두 ALL, REQ-STAT-24)일 때만 막대를 그리고, 아니면 표만 보인다. ALL로 대체한 기간은 "전체 시장 기준"을 함께 보인다(REQ-STAT-24). 세부 유형은 `sub`로 고른다. 없거나 보일 수 없는 유형이면 `/stats`로 보낸다. 시장을 바꿀 수 있고, 표본 기간, 건수, 계산 방법과 한계를 보인다. 캐시 1시간 (ADR-0009) | 명세 §14.1, ADR-0009, 사용자 결정 2027-01-02 (#116) | 단위 | DONE |
| REQ-WEB-42 | `GET /api/stats`: 보일 수 있는 모든 유형(REQ-WEB-05)의 이름, 표본 기간과, 시장(전체, 코스피, 코스닥)과 기간(당일, 1일, 5일, 20일 뒤)마다 실제 주가 변화(REQ-STAT-41) 평균, 중앙값, 건수, ALL 대체 여부를 한 번에 준다. 통계 고지를 함께 준다. 캐시 1시간 (ADR-0009) | 명세 §14.3, 사용자 결정 2027-01-02 (#116) | 통합 | DONE |

### DB 스키마

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-DB-01 | PostgreSQL 16, Flyway. 마이그레이션은 `src/main/resources/db/migration/` (ADR-0002, ADR-0007) | 명세 §16 | 저장소 | DONE |
| REQ-DB-02 | 시각 컬럼은 `timestamptz`, 애플리케이션에서 KST로 바꾼다 | 명세 §16 | 저장소 | DONE |
| REQ-DB-03 | 테이블은 그 기능 단계의 마이그레이션에서 만든다: V1 골격, V2 수집, V3 가격, V4 분류(`disclosure_type`), V5 통계(V5_1 목록 인덱스, V5_2 공휴일, V5_3 실제 주가 변화), V6 분류 뷰, V7 요약, V8 발송. 분류를 통계보다 먼저 만들어 한 칸씩 밀었다(PLAN-48) | 명세 §16 | 수동 | TODO |
| REQ-DB-04 | `shedlock`(name PK, lock_until, locked_at, locked_by)과 Spring Batch 6 메타 테이블은 V1에서 만든다 | 명세 §7.5, §16 | 저장소 | DONE |
| REQ-DB-05 | `stock_master`: stock_code char(6) PK, corp_code char(8) UNIQUE, name, market(KOSPI, KOSDAQ), listed, listed_shares, 이름 앞부분 검색 인덱스. corp_code는 DART `corpCode.xml` 매핑 이슈(REQ-COL-26) 전까지 NULL이다. 목록에서 빠진 종목은 지우지 않고 listed=false (PLAN-46 D1, D2) | 명세 §16 | 저장소 | DONE |
| REQ-DB-06 | `disclosure_type`: type_code PK, label_ko, name_regex(OTHER는 NULL), is_important, enabled | 명세 §16 | 저장소 | DONE |
| REQ-DB-07 | `disclosure`: rcept_no char(14) PK, corp_code, stock_code, corp_name, corp_cls(char(1), 조회 시점 값, REQ-COL-36), report_nm, rcept_dt, first_seen_at, is_correction, original_rcept_no, type_code(FK는 `disclosure_type`을 만드는 마이그레이션에서, PLAN-25 D2), sub_type, confidence(CERTAIN, UNCERTAIN), facts jsonb, d0 | 명세 §16 | 저장소 | DONE |
| REQ-DB-08 | `disclosure`에 processing_stage(CHECK 6종), stage_updated_at, retry_count, version을 둔다 (ADR-0003) | 명세 §16 | 저장소 | DONE |
| REQ-DB-09 | `disclosure` 인덱스: (stock_code, d0 DESC), (type_code, sub_type, d0), (rcept_dt)(V5_1에서 만들었다, PLAN-72), 정체 건 부분 인덱스(processing_stage, stage_updated_at) | 명세 §16 | 저장소 | TODO |
| REQ-DB-10 | `daily_price`: (stock_code, trade_date) PK, market(KOSPI, KOSDAQ. 그날 `MKT_NM`), close numeric(14,2), change numeric(14,2)(전일대비, 부호 포함), volume. 유가, 코스닥 일별매매정보만 적재한다(REQ-COL-07). 등락률은 change / (close − change)와 같아 두지 않고, 상장주식수는 REQ-DATA-08을 따른다 (ADR-0008, 사용자 결정 2026-11-24, #41) | 명세 §16 | 저장소 | DONE |
| REQ-DB-11 | `daily_price`는 연 단위 파티션 + DEFAULT 파티션이고, 다음 해 파티션은 12월에 배치가 만든다 | 명세 §16 | 저장소 | DONE |
| REQ-DB-12 | `market_index`: (index_code(KOSPI, KOSDAQ), trade_date) PK, close numeric(10,2) | 명세 §16 | 저장소 | DONE |
| REQ-DB-13 | `event_return`: rcept_no PK FK, model(MARKET_MODEL, MARKET_ADJ), car_0_0, car_0_1, car_0_5, car_0_20, ret_0_0, ret_0_1, ret_0_5, ret_0_20(REQ-STAT-41), excluded_reason, complete | 명세 §16 | 저장소 | DONE |
| REQ-DB-14 | `type_stat`: (type_code, sub_type 기본 '-', market(KOSPI, KOSDAQ, ALL), win(0, 1, 5, 20)) PK, mean_car, median_car, win_rate, std_car, t_stat, mean_ret, median_ret, ret_win_rate, car_bins, ret_bins(REQ-STAT-42), sample_n, period_from, period_to, visible | 명세 §16 | 저장소 | DONE |
| REQ-DB-15 | `disclosure_summary`: rcept_no PK FK, source(AI, FALLBACK), headline varchar(60), reason varchar(120), model | 명세 §16 | 저장소 | TODO |
| REQ-DB-16 | `subscriber`: chat_id bigint PK, plan(FREE), active, quiet_from, quiet_to(0～23), stopped_at | 명세 §16 | 저장소 | TODO |
| REQ-DB-17 | `watchlist`: (chat_id FK ON DELETE CASCADE, stock_code FK) PK, stock_code 인덱스(공시 종목 → 구독자 역조회) | 명세 §16 | 저장소 | TODO |
| REQ-DB-18 | `send_log`: identity PK, rcept_no, destination_type(CHANNEL, USER), chat_id, status(SENDING, SENT, FAILED, BLOCKED), attempt_count, error_code, latency_ms, sent_at | 명세 §16 | 저장소 | TODO |
| REQ-DB-19 | `facts` JSONB는 유형별 record로 매핑하고 `Map`을 domain 밖으로 내보내지 않는다 | 명세 §16 | 단위 | DONE |
| REQ-DB-20 | JPA 연관관계 매핑을 쓰지 않고 ID로 참조한다 | 명세 §16 | 아키텍처 | WIP |
| REQ-DB-21 | enum 컬럼은 `EnumType.STRING`이고 값은 CHECK 제약과 같다 | 명세 §16 | 저장소 | DONE |
| REQ-DB-22 | 컬럼 삭제와 이름 변경은 두 번에 나눈다(추가 → 코드 전환 배포 → 제거) | 명세 §7.5 | 수동 | TODO |

### NFR 비기능

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-NFR-01 | `first_seen_at` → 채널 전송 완료 지연 중앙값 90초 이내 | 기획 §11, 명세 §15 | 수동 | TODO |
| REQ-NFR-02 | `first_seen_at` → 채널 전송 완료 지연 p95 3분 이내 | 명세 §15 | 수동 | TODO |
| REQ-NFR-03 | 평일 07:00 이상 20:00 미만 수집 성공률 99% 이상(폴링 회차 기준) | 명세 §15 | 수동 | TODO |
| REQ-NFR-04 | 매 거래일 21:00까지 `type_stat` 갱신 완료 | 명세 §15 | 수동 | TODO |
| REQ-NFR-05 | 월 운영비 기준은 LLM 월 예산 상한(REQ-PRE-08)과 함께 정한다. 서버 비용은 0 (OQ-21) | 기획 §2, 명세 §15, 충돌 결정 | 수동 | TODO |

### OPS 운영

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-OPS-01 | 지표는 해당 기능 단계에서 코드와 함께 심는다 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-02 | `collector.poll.success`/`failure`: 10분 연속 실패 시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-03 | `collector.new_disclosures`: 평일 장중 60분간 0건이면 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-04 | `pipeline.failures{stage}`, `pipeline.stuck`: FAILED 발생 또는 정체 10건 초과 시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-05 | `notifier.latency`: p95 5분 초과 시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-06 | `notifier.queue.pending`: 500건 초과 시 알림 → REQ-OPS-20 | 명세 §15.1 | 수동 | 폐기 |
| REQ-OPS-07 | `summary.fallback.ratio`: 1시간 기준 50% 초과 시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-08 | `batch.job.status`: 실패 즉시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-09 | `llm.cost.month`: 예산 80% 도달 시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-10 | 장애 알림은 Grafana 알림 규칙 → 관리자 전용 봇. 서비스 봇과 토큰을 분리한다 | 기획 §5, 명세 §15.1 | 수동 | TODO |
| REQ-OPS-11 | 단일 서버 Docker Compose(caddy, app-server, postgres, redis, prometheus, grafana) → REQ-OPS-21 | 명세 §15.2 | 수동 | 폐기 |
| REQ-OPS-12 | app-batch는 호스트 cron이 `docker compose run --rm app-batch`로 실행한다. 등록할 잡에 `holidayJob` 매일 06:00을 포함한다(빠지면 실패 알림 없이 공시가 없는 날 화면이 안내 한 줄로 남는다, PLAN-81) | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-13 | 배포는 이미지 교체(`docker compose pull && up -d app-server app-sender`) | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-14 | PostgreSQL은 매일 `pg_dump`를 암호화해 서버 밖 오브젝트 스토리지에 7일 보관한다 | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-15 | 개인정보는 chat_id뿐이고, 로그에는 chat_id 뒤 4자리만 남긴다 | 명세 §7.4, §15.2 | 단위 | TODO |
| REQ-OPS-16 | `send_log`는 90일 지난 행을 월 1회 삭제한다 | 명세 §15.2 | 배치 | TODO |
| REQ-OPS-17 | 시크릿은 서버 `.env`(권한 600)로 주입하고 레포에는 `.env.example`만 둔다 → REQ-OPS-24 | 명세 §7.1 | 수동 | 폐기 |
| REQ-OPS-18 | GitHub Actions에는 배포용 SSH 키만 저장한다 | 명세 §7.1 | 수동 | TODO |
| REQ-OPS-19 | 매주 발송 실패와 지연 로그, 오분류 샘플 10건, 권유성 표현 무작위 5건, AI 비용을 점검한다 | 기획 §10 | 수동 | TODO |
| REQ-OPS-20 | `sender.consumer.lag`와 `sender.delayed.size` 합계 500건 초과 시 알림 | 명세 §15.1 | 수동 | TODO |
| REQ-OPS-21 | 동아리 공용 서버 Docker Compose(리버스 프록시, app-server, app-sender, postgres, redis, kafka, schema-registry). 관측 스택은 OQ-20 (ADR-0004) | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-22 | 전용 Docker 네트워크(`internal: true`)에 두고 kafka, schema-registry, postgres, redis는 외부 포트를 열지 않는다 | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-23 | 컨테이너마다 메모리 한도를 둔다 | 명세 §15.2 | 수동 | TODO |
| REQ-OPS-24 | 시크릿은 서비스별 파일로 나눠 파일 마운트(권한 600)로 주입하고 레포에는 예시 파일만 둔다 | 명세 §7.1 | 수동 | TODO |
| REQ-OPS-25 | 유출을 가정한 키 회전 절차를 두고, LLM 키에는 제공자 쪽 월 지출 한도를 건다 | 명세 §7.1 | 수동 | TODO |

### TEST 테스트 전략

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-TEST-01 | 단위 테스트는 Spring 컨텍스트 없이 `src/test`에 둔다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-02 | 골든 테스트는 실제 공시 응답 스냅샷으로 `src/test/resources/golden/`에 둔다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-03 | 모든 client는 녹화한 실제 응답(인증 값 제거)으로 WireMock 계약 테스트를 `src/test`에 둔다 | 명세 §7.6 | 계약 | TODO |
| REQ-TEST-04 | 아키텍처 테스트는 `src/test/java/bayes/architecture`에 둔다 (ADR-0007) | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-05 | 저장소 테스트는 Testcontainers PostgreSQL, Redis로 `src/integrationTest`에 둔다. H2 금지 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-06 | 통합 테스트는 Testcontainers(PostgreSQL, Redis, Kafka, Schema Registry) + WireMock으로 `src/integrationTest`에 둔다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-07 | 배치 테스트는 spring-batch-test + Testcontainers로 `src/integrationTest`에 둔다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-08 | 교차검증은 `research/tests`의 pytest로 하고 빌드에 넣지 않는다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-09 | `./gradlew test`는 도커 없이, `./gradlew integrationTest`는 도커가 있어야 돈다 | 명세 §4.1 | 수동 | TODO |
| REQ-TEST-10 | 명세 임계값은 바로 위와 아래를 모두 테스트한다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-11 | 실제 LLM 호출 테스트는 기본 빌드에서 뺀다 | 명세 §7.6 | 수동 | TODO |
| REQ-TEST-12 | 발송 통합 테스트는 Testcontainers(Kafka, Schema Registry, PostgreSQL, Redis) + WireMock으로 `src/integrationTest`에 둔다 | 명세 §7.6 | 수동 | TODO |

### CI CI, 배포

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-CI-01 | 모든 PR에서 `harness.yml` 센서가 돈다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-02 | `ci.yml`은 `backend/`나 `ci.yml`이 바뀐 PR과 모든 develop 푸시에 build(단위, 아키텍처, spotlessCheck)와 integrationTest를 돌린다 (#66에서 "모든 PR"을 바뀐 쪽만으로 변경) | 명세 §7.7, #66 | 수동 | TODO |
| REQ-CI-03 | `ci.yml`은 JaCoCo로 domain과 모듈 커버리지 70% 이상을 게이트로 건다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-04 | `release.yml`은 main 푸시에 Jib 이미지를 GHCR에 올리고 SSH로 배포한다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-05 | 배포 후 헬스체크가 실패하면 이전 태그로 롤백한다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-06 | `nightly.yml`은 매일 03:00 실제 DART API 스모크 테스트로 응답 스키마 변화를 감지한다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-07 | 브랜치, 커밋, 이슈, PR은 `git-convention.md`를 따른다 | 명세 §7.7 | 수동 | TODO |
| REQ-CI-08 | `ci.yml`은 `frontend/`나 `ci.yml`이 바뀐 PR과 모든 develop 푸시에 프론트 포맷 검사, 린트, 타입 검사, 단위 테스트, 빌드를 돌린다 | #66 | 수동 | TODO |

### PRE 착수 전 확인

| ID | 요구사항 | 출처 | 검증 방법 | 상태 |
|---|---|---|---|---|
| REQ-PRE-01 | OpenDART 일일 호출 한도와 백필, 폴링, 상세 조회 호출 수 추정, `pblntf_ty`로 백필 범위 축소 가능 여부 (1단계 전). 결과(2026-11-14, #32): 한도는 하루 약 20,000건(개발가이드 020 설명, 키마다 다를 수 있음). 평일 하루 목록 18페이지(2026-11-13, 1,725건). 실시간 수집 약 1,700~2,500회/일(평일 회차 846회 × 2~3호출), 안전망(REQ-COL-32, 78회 × 약 18페이지) 포함 약 3,100~3,900회/일. 백필 전체 약 22,500회로 하루 한도 초과, `pblntf_ty` B, D, I로 좁히면 하루 5페이지로 약 6,250회. 대상 7개 유형은 B(유상증자, CB, 자사주, 무상증자), D(대량보유), I(주식소각, 공급계약)에 있고 표본 11건이 모두 B, D, I 안에 있었다. 상세 조회 호출 수(2027-01-01, #84): 원문은 공시당 1회, 대상 7개 유형은 하루 평균 76건, 최대 265건이라 수집과 더해도 하루 약 4,200회 이하다 | 기획 §10, 명세 §18 | 수동 | DONE |
| REQ-PRE-02 | `list.json`의 같은 날 안 정렬이 접수 순인지 (1단계 전). 중간 결과(2026-11-14, #32): 하루치 1,725건을 18페이지로 받으면 중복, 누락이 없다. 순서는 접수번호 순이 아니다(출처별 앞자리 00, 10, 60, 80, 90 안에서도 역전이 있다). 새 공시가 맨 앞에만 붙는지는 평일 실측이 남았다. REQ-COL-32가 있어 1단계를 막지 않는다 | 명세 §18 | 수동 | TODO |
| REQ-PRE-03 | KIS 수정주가 범위, 초당 한도, 상장폐지 조회, 토큰 발급 제한, 일자별 상장주식수, 오류 코드 (2단계 전). ADR-0008로 KIS는 research 교차검증용이 됐다. 중간 결과(2026-11-24, #41, 공식 GitHub 예제 기준): 일봉 `FHKST03010100`의 `FID_ORG_ADJ_PRC` 0이 수정주가, 1이 원주가, 호출당 최대 100건. 지수 일자별 `FHPUP02120000`(코스피 0001, 코스닥 1001). 주식기본조회 `CTPF1002R`에 `mket_id_cd`, `lstg_stqt`, `lstg_abol_dt`. 토큰 유효 1일, 6시간 안 재신청은 같은 토큰, 발급 1분에 1회. 한도 초과 `EGW00201`. 초당 한도 숫자는 공식 출처에서 찾지 못함. 실호출 확인은 키 발급 뒤 | 명세 §18 | 수동 | TODO |
| REQ-PRE-04 | 공시서류원본 API가 거래소 공시(공급계약, 주식소각) 원문을 주는지, 유형별 샘플 10건 파싱 가능 여부 (4단계 전). 결과(2027-01-01, #84): 원문을 준다. 7개 유형 10건씩 모두 받았고, 핵심 숫자는 유상증자 9건, 나머지 유형은 10건에서 읽혔다(유상증자 1건은 회생채권 출자전환이라 자금이 없다). 근거는 `research/dart/RESULT.md` | 명세 §18 | 수동 | DONE |
| REQ-PRE-05 | 주요사항보고서(DS005), 지분공시(DS004) 엔드포인트와 필드명 매핑표 (4단계 전). 결과(2027-01-01, #84): 매핑표는 `research/dart/RESULT.md`. 전용 API는 정정되면 원본 접수번호가 사라지고 마지막 정정본의 값만 남는다(표본의 유상증자 원본 67건 중 50건) | 명세 §18 | 수동 | DONE |
| REQ-PRE-06 | 종목 마스터의 시장 구분, 상장주식수 공식 출처 (1단계 전). 중간 결과(2026-11-24, #41): 출처는 KRX Open API로 정했다(ADR-0008). 유가증권, 코스닥 일별매매정보와 종목기본정보는 2010-01-04부터, 코넥스는 2013-07-01부터, 키당 하루 10,000건, 키 유효 1년. 결과(2026-11-24, #41, 실호출, 녹화 `src/test/resources/krx/`): 일별매매정보(`sto/stk_bydd_trd`, `sto/ksq_bydd_trd`, `sto/knx_bydd_trd`, 요청 `basDd=yyyyMMdd`)는 `OutBlock_1` 배열이고 행마다 `ISU_CD`(6자리 단축코드), `ISU_NM`, `MKT_NM`(KOSPI, KOSDAQ, KONEX. 그날 기준), `TDD_CLSPRC`(종가), `CMPPREVDD_PRC`(전일대비, 부호 포함), `FLUC_RT`(등락률 %, 소수 둘째 자리), `TDD_OPNPRC`, `TDD_HGPRC`, `TDD_LWPRC`, `ACC_TRDVOL`, `ACC_TRDVAL`, `MKTCAP`, `LIST_SHRS`(상장주식수)가 있다. 값은 모두 쉼표 없는 문자열이다. 종목기본정보(`sto/stk_isu_base_info`, `sto/ksq_isu_base_info`)는 `ISU_CD`가 12자리 표준코드이고 단축코드는 `ISU_SRT_CD`, 시장은 `MKT_TP_NM`, 그 밖에 `LIST_DD`, `PARVAL`, `LIST_SHRS`가 있다. basDd 기준 스냅샷이다. 비거래일, 당일, 2010-01-04 전은 `{"OutBlock_1":[]}`(200) → 출처는 REQ-DATA-14로 바뀌었다. 형식은 `src/test/resources/publicdata/README.md`, 녹화 `krx/`는 삭제 (#70) | 명세 §18 | 수동 | DONE |
| REQ-PRE-07 | 텔레그램 채널, 서비스 봇, 관리자 봇 이름 선점 (6단계 전). 2026-11-24 확보: 채널 `@bayes_kr`(공개, 토론 그룹 미연결), 서비스 봇 `@bayes_kr_bot`, 관리자 봇(username은 추측하기 어렵게 정했고 레포에 남기지 않는다) | 명세 §18 | 수동 | DONE |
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
| REQ-GATE-06 | 게이트 0 판정: GATE-01～05 모두 통과 시 Go | 기획 §10 | 게이트 | TODO |
| REQ-GATE-07 | 게이트 1: 3개 이상 유형에서 결과 부호가 선행 연구와 같다(예: 제3자배정 양, 일반공모 음). 근거(2026-12-11, #56): 선행 연구 부호가 있는 5유형(유상증자 음, 자기주식 취득, 자기주식 소각, 무상증자, 공급계약 양)과 ALL 1일, 5일 창을 비교하면 #57 전 규칙은 3개, 백필 D0를 접수일로 두는 지금 규칙은 5개가 같다(이 중 유상증자 1일, 5일과 소각 5일은 t 절댓값 < 2. 빼고 세도 1일 4개, 5일 3개). 접수일 기준으로 결정(OQ-11 후속)하고 #57에서 구현해 다시 계산한 값도 같다(2026-12-24). 유상증자는 부호가 약하다: 당일(CAR(0,0))은 +1.80%(t 8.0), 출처 논문과 같은 창인 CAR(-1,+1)은 +1.24%(t 2.9)로 반대이고, 5일 평균은 오염 사건을 넣으면 +2.37%가 된다. 유상증자를 빼도 1일, 5일 모두 4개가 같다. 출처와 숫자는 `research/gate1/RESULT.md` | 기획 §10, 명세 §10 | 게이트 | DONE |
| REQ-GATE-08 | 게이트 1: Python 교차검증 오차 0.1%p 이내 (REQ-STAT-36 결과). 근거(#57 새 D0 규칙, 2026-12-24): visible 키 84개 최대 차이 0.000000%p | 기획 §10 | 게이트 | DONE |
| REQ-GATE-09 | 게이트 1: MVP 유형 중 4개 이상이 표본 30건 이상. 근거(#56): ALL 5일 창에서 7유형 모두 30건 이상(무상증자 245건이 가장 적다) | 기획 §10 | 게이트 | DONE |
| REQ-GATE-10 | 게이트 1: 공시 발생부터 통계 조회까지 1초 이내. 범위는 수집 시각부터 분류 완료까지 + 통계 조회 (PLAN-56 D3). 근거(#56): 통계 조회는 84행 `type_stat`, ALL 대체 경로에서 p99 캐시 미적중 19.97ms, 적중 8.84ms(`TypeStatLookupLatencyIntegrationTest`, 로컬 Testcontainers). 수집부터 분류까지는 평일 장중 app-server 실행 2회(2026-12-18, 12-24)의 정상 상태 100건에서 p50 18.5ms, p95 34.1ms, p99 49.2ms, 최대 71.4ms(로컬, 실행마다 첫 수집 회차 제외) | 기획 §10 | 게이트 | DONE |
| REQ-GATE-11 | 게이트 1: 제외 사유별 건수 리포트로 생존 편향 크기를 확인. 근거(#57 새 D0 규칙, 2026-12-24): 유형별 제외 비율 16 ~ 47%, 대부분 오염. 오염 제외가 유상증자 5일 평균을 +2.37%에서 -0.61%로 바꾼다(빠진 사건 평균 +8.42%). 시세 없음(상장폐지, 정지)은 유상증자 9.6%, 나머지 2.4% 이하 | 명세 §10 | 게이트 | TODO |
| REQ-GATE-12 | 게이트 1 판정: GATE-07～10 모두 통과 시 Go. 부호가 다르면 계산 오류부터 의심하고 1주 추가 검토. 판정(2026-12-24, 사용자): 조건부 Go. 조건은 유상증자를 배정 방식별 세부 유형으로 나눌 수 있게 되면 GATE-07의 유상증자 부호를 다시 확인하는 것이다(지금은 출처 논문과 같은 창에서 부호가 반대다). 유상증자를 빼도 4개 유형이 같아 기준을 넘는다 (#79). 조건 확인 근거(2027-01-01, #89, 기준일 2026-11-25): 선행 연구 부호는 계산 전에 정했다(PLAN-89). 주주배정(199건)은 1일 -14.11%(t -18.2), 5일 -13.55%이고 출처 논문과 같은 창 CAR(-1,+1)은 -14.85%(논문 -13.83%)로 부호가 같다. 제3자배정(885건)은 1일 +3.45%(t 9.4), 5일 +2.80%(t 5.9)로 부호가 같다. 일반공모(51건)는 1일 -4.75%(t -2.7)이고 비교할 국내 연구를 찾지 못해 세지 않았다. 제3자배정은 대상 1,028건 중 143건이 1일 창에서 빠졌고 이 중 141건은 D0나 다음 날 거래량이 0이라 수익률이 없다(REQ-STAT-10). 제3자배정의 출처 논문은 초록만 확인했다. 조건 판정(2027-01-01, 사용자): 충족 | 기획 §10 | 게이트 | DONE |
| REQ-GATE-13 | 게이트 2: 채널 구독자 + 봇 사용자 1,000명 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-14 | 게이트 2: 주간 활성 비율 30% 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-15 | 게이트 2: 4주 유지율 40% 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-16 | 게이트 2: 주간 샘플 50건 오분류율 5% 이하 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-17 | 게이트 2: 설문 "통계가 유용하다" 60% 이상 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-18 | 게이트 2 판정: GATE-13～17 중 4개 이상 통과 시 Go | 기획 §10 | 게이트 | TODO |
| REQ-GATE-19 | 게이트 3: REQ-LEGAL-06의 확인 결과 신고가 필요하면 신고를 완료한다. 비상업 운영 중에는 판정하지 않는다 (ADR-0008, OQ-24) | 기획 §10 | 게이트 | 재검토 |
| REQ-GATE-20 | 게이트 3: 활성 사용자 사전 신청에서 3% 이상이 유료 의향. 비상업 운영 중에는 판정하지 않는다 (ADR-0008, OQ-24) | 기획 §10 | 게이트 | 재검토 |
| REQ-GATE-21 | 게이트 3: 예상 유료 매출이 월 운영비의 2배 이상. 비상업 운영 중에는 판정하지 않는다 (ADR-0008, OQ-24) | 기획 §10 | 게이트 | 재검토 |
| REQ-GATE-22 | 게이트 3: 주당 운영 시간 5시간 이하 | 기획 §10 | 게이트 | TODO |
| REQ-GATE-23 | 게이트 3 판정: GATE-19～22 모두 통과 시 Go. 비상업 운영 중 판정은 OQ-24로 정한다 (ADR-0008) | 기획 §10 | 게이트 | 재검토 |
