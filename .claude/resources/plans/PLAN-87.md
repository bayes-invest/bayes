# [PLAN-87] 공시 원문에서 세부 유형과 핵심 숫자 읽기 (4종)

> 이슈: #87 / 브랜치: feat/87-disclosure-detail-parser
> 요구사항: REQ-CLS-03, 04, 05, 08, REQ-CLS-12~17, 19, 20, 21, 24, REQ-CLS-26~30, 32, 33, 37, 38, REQ-DB-19, REQ-BASE-08, 21, 44, REQ-BASE-47, 48, 49

## 목표
유상증자, CB, 자사주, 공급계약 공시의 원문(`document.xml`)에서 세부 유형과 핵심 숫자를 읽어 저장한다. 상세 화면, 요약, 통계 블록이 쓸 값이다.
분류 완료(CLASSIFIED)는 원문을 읽은 뒤로 옮긴다.

## 확인한 사실
- 읽을 위치는 `research/dart/RESULT.md` 매핑표를 따른다. 저장해 둔 표본에서 4종의 코드는 문서마다 한 번만 나온다
- 자사주 표본 10건은 직접 취득에 `ACQ_OSTK_PRC`만, 신탁에 `SIG_PRC`만 있다. 칸의 유무로 DIRECT, TRUST를 가를 수 있다
- 없는 접수번호로 부르면 ZIP 대신 XML로 `status` 013이 온다(2027-01-01 실제 호출 1회). 원문이 아직 없는 새 공시가 같은 코드인지는 재지 못했다
- 표본 원문은 압축을 풀어 최대 약 271KB다
- **실시간으로는 직전 거래일 종가가 아직 없다.** 포털은 다음 영업일 13시 이후에 올리고 `dailyPriceJob`은 18:00에 돈다(REQ-STAT-26). 그날 18시 전 공시에는 전전 거래일 종가까지만 있다 (D4)
- **복구 스케줄러(REQ-BASE-47)가 아직 없다.** 지금 분류는 외부 호출이 없어 문제가 없었지만, 원문 호출이 들어가면 실패한 공시가 COLLECTED에 영원히 남는다 (D1). 유형도 비어 웹 목록의 중요 공시에서 빠진다 (D2)

## 영향 범위
- 신규: `backend/src/main/java/bayes/domain/disclosure/` - `DisclosureDetail`, `DisclosureFacts`(유형별 record), `DisclosureSubType`, `Confidence`, `ParseResult`, `MarketCapRatio`
- 신규: `backend/src/main/java/bayes/domain/disclosure/port/DisclosureDocumentSource.java`, 시가총액 조회 포트
- 수정: `backend/src/main/java/bayes/domain/disclosure/{Disclosure, DisclosureState}.java` - 세부 유형, 핵심 숫자, 확실성
- 신규: `backend/src/main/java/bayes/client/dart/DartDocumentSource.java`, 수정: `DartClientConfiguration`, `DartProperties`, `application.yml`(초당 호출 제한)
- 수정: `backend/src/main/java/bayes/persistence/` - 공시 저장과 조회, 시가총액 조회
- 신규, 수정: `backend/src/main/java/bayes/module/classifier/service/` - 유형별 파서, 분류 서비스
- 신규(D1): `backend/src/main/java/bayes/module/classifier/{scheduler, config}/`
- 수정: `backend/build.gradle`, `libs.versions.toml` - jsoup
- 수정: `.claude/spec/{requirements, open-questions}.md`, `research/dart/RESULT.md`(측정 결과)
- 마이그레이션 없음. `sub_type`, `confidence`, `facts` 컬럼은 V2에 있다

## 구현 계획
1. **domain**: 값과 상태 (REQ-CLS-12~17, 26, 27, 30, REQ-DB-19)
   - `enum DisclosureSubType { THIRD_PARTY, PUBLIC, SHAREHOLDER, MIXED, PRIVATE, DIRECT, TRUST }`, `RightsIssueMethod.subTypeOf(String): DisclosureSubType`
   - `sealed interface DisclosureFacts`: `RightsIssueFacts`(조달금액, 자금 목적 6개), `CbIssueFacts`(권면총액, 전환가액), `BuybackFacts`(취득 예정 금액), `SupplyContractFacts`(계약금액, 매출액 대비). 시총 대비 비율과 기준일은 앞의 3종에 둔다. 공급계약은 공시에 적힌 매출액 대비를 쓴다
   - `ParseResult.certain(subType, facts)`, `ParseResult.uncertain(subType, facts, reason)`. 읽은 값까지는 남긴다. MIXED는 숫자가 다 있어도 UNCERTAIN
   - `MarketCapRatio.of(BigDecimal amount, MarketCapBasis basis, LocalDate rceptDt): Optional<MarketCapRatio>`. 기준(종가, 기준일, 주식수)이 없거나 0이거나 10일 넘게 오래됐으면 빈 값
   - `Disclosure.assignType(type)`, `Disclosure.retryOrFail(clock): boolean`, `Disclosure.classify(type, originalRceptNo, DisclosureDetail, clock)`을 더한다. 기존 3개 인자 메서드는 그대로 둔다(#48의 확인받은 먼저 테스트를 고치지 않는다)
2. **module/classifier/service**: 유형별 파서 (REQ-CLS-03~05, 08, 19~21, 24, 28, 29, 38)
   - `DisclosureDetailParser { DisclosureTypeCode type(); ParseResult parse(String document); }`, 구현 4개
   - 주요사항보고서는 `TE`, `TU` 칸의 코드로, 공급계약은 라벨 오른쪽 칸으로 찾는다. 정정공시는 정정 전후 표를 지나 본문("1. 판매")부터 본다
   - "-"와 빈 칸은 값 없음이다. 필수: 유상증자 방식과 자금 1개 이상, CB 발행방법, 권면총액, 전환가액, 자사주 금액, 공급계약 금액과 비율
   - 파서 안의 오류는 UNCERTAIN으로 바꾼다 (REQ-CLS-32)
   - 표 읽기에 jsoup을 쓴다. 원문에 `&DB센터`처럼 깨진 엔티티와 닫지 않은 태그가 있어 JDK XML 파서로는 읽지 못하고, 정규식보다 중첩 표에 안전하다
   - 기동할 때 파서가 빠진 유형이 있으면 실패한다 (REQ-BASE-08, D3)
3. **client/dart**: `DartDocumentSource.fetch(rceptNo): String` (REQ-CLS-38, REQ-BASE-11, 21)
   - ZIP의 첫 파일을 읽는다. 푼 크기가 상한을 넘으면 실패. utf-8로 읽고 실패하면 cp949
   - ZIP이 아니면 `status`를 읽어 기존 규칙으로 예외를 만든다. 013과 014는 원문이 아직 없을 수 있어 재시도 가능으로 둔다. 바로 다시 부르지 않고 복구 경로(D1)가 다시 부른다
   - 공시가 몰릴 때를 위해 초당 호출 제한을 설정값으로 둔다(공공데이터포털 client와 같은 방식)
4. **persistence**: 세부 유형, 확실성, `facts`(JSONB) 저장과 조회. 접수일 전 종가와 현재 상장주식수 조회 (REQ-DB-19, REQ-CLS-26)
5. **module/classifier/service**: `ClassifyCommandService` (REQ-CLS-32, 33, REQ-BASE-44)
   - 공시 읽기 → 1차 유형 → (D2) 유형 저장 → 원문 호출과 파싱(트랜잭션 밖) → 짧은 트랜잭션으로 상세 저장, CLASSIFIED 전이, 이벤트 발행
   - 원문 호출 실패는 예외로 올리고 COLLECTED에 남긴다. OTHER는 원문을 부르지 않는다
   - 한 메서드 안에서 트랜잭션을 나눠야 해 `TransactionTemplate`을 쓴다
6. **복구** (D1): COLLECTED 정체 건을 5분마다 `DisclosureCollectedEvent`로 다시 발행
7. **측정**: 평일 장중에 새 공시가 목록에 나온 뒤 원문을 받을 때까지의 시간을 잰다. 첫 기회는 2027-01-04(월). 결과는 `RESULT.md`에 적는다

### 범위 밖
- 주식소각, 무상증자, 대량보유 파서(#88), 과거 공시에 세부 유형을 채우고 통계를 다시 내는 것(#89)
- 상세 화면, 요약, UNCERTAIN 메시지의 통계 생략(REQ-CLS-31), `classify_review` 뷰(REQ-CLS-34), 유형별 20건 골든셋(REQ-CLS-36)

## 결정 필요
> 2027-01-01 사용자 결정: D1~D4 모두 추천안(A)
- [x] D1. 원문을 못 받은 공시의 재시도 - **A(추천). COLLECTED 복구를 이번에 만든다.** 5분마다 다시 시도하고, 3회를 넘거나 접수일이 지나면 FAILED와 관리자 알림 (OQ-12 추천안 1) / B. 별도 이슈로 미룬다. 그동안 실패한 공시는 COLLECTED에 남는다
- [x] D2. 1차 유형을 저장하는 때 - **A(추천). 원문을 부르기 전에 저장한다.** 원문이 늦어도 목록에 유형이 보인다. 처리 단계는 COLLECTED 그대로 / B. 원문을 읽은 뒤 한 번에 저장한다
- [x] D3. 파서가 아직 없는 3종(#88) - **A(추천). 지금처럼 유형만 붙여 CLASSIFIED로 넘기고 확실성은 비운다.** 기동 검사는 이 3종을 예외 목록으로 두고 #88에서 지운다 / B. UNCERTAIN으로 저장한다. 읽기에 실패한 공시와 섞인다
- [x] D4. 시총 대비 비율의 종가 - **A(추천). 접수일 전 종가 중 DB에 있는 가장 최근 값을 쓰고 기준일을 함께 저장한다.** 접수일보다 10일 넘게 오래됐으면 비율을 비운다 / B. 직전 거래일 종가만 쓴다. 18시 전 공시는 대부분 비율이 빈다

## 검증

> 먼저 테스트 확인: 완료 (2027-01-01)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-CLS-12~15 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/disclosure/RightsIssueMethodTest.java` | 제3자배정, 일반공모, 주주배정, 주주배정후 실권주 일반공모 → SHAREHOLDER. 주주우선공모, 두 방식 혼합, 빈 값, "-" → MIXED |
| REQ-CLS-26, 27 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/disclosure/MarketCapRatioTest.java` | 금액 / (종가 × 주식수)를 퍼센트로, 종가 기준일과 함께. 10일 전 종가는 쓰고 11일 전은 비운다. 접수일 당일 종가는 쓰지 않는다. 종가, 주식수, 금액이 없거나 종가, 주식수가 0이면 빈 값 |
| REQ-CLS-03, 04, 05, 08, 16, 17, 19, 20, 21, 24, 28 | 골든 | 먼저 | `backend/src/test/java/bayes/module/classifier/service/DisclosureDetailParserTest.java` | 커밋한 실제 원문 6개(유상증자, CB, 자사주 직접과 신탁, 공급계약 두 서식)의 세부 유형과 숫자. 정정 공급계약은 정정 전 값이 아니라 본문 값 |
| REQ-CLS-29, 30, 32 | 단위 | 먼저 | `backend/src/test/java/bayes/module/classifier/service/DisclosureDetailParserTest.java` | 쉼표와 단위 제거. 필수 숫자가 "-"면 UNCERTAIN이고 읽은 값은 남는다. MIXED는 UNCERTAIN. 표가 없는 문서와 빈 문서도 예외 없이 UNCERTAIN |
| REQ-CLS-33, REQ-BASE-46, 47, 48, 49 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/disclosure/DisclosureDetailClassifyTest.java` | 상세와 함께 분류하면 세부 유형, 숫자, 확실성이 남는다. COLLECTED가 아니면 거절. 원문 전에 유형만 저장하면 단계는 그대로. 복구는 3회까지 재시도, 4회째 FAILED. 접수일 23:59는 재시도, 다음 날 00:00은 FAILED. 백필은 거절 |
| REQ-BASE-08 | 단위 | 나중 | `backend/src/test/java/bayes/module/classifier/service/DisclosureDetailParsersTest.java` | 파서가 빠지거나 겹치면 실패 (D3 반영) |
| REQ-CLS-38, REQ-BASE-11, 21 | 계약 | 나중 | `backend/src/test/java/bayes/client/dart/DartDocumentSourceContractTest.java` | utf-8과 cp949 ZIP, 013(실제 응답), 020, 깨진 ZIP, 상한을 넘는 파일, 5xx 재시도, 예외에 인증키 없음 |
| REQ-DB-19, REQ-CLS-26 | 저장소 | 나중 | `backend/src/integrationTest/java/bayes/persistence/JdbcDisclosureRepositoryIntegrationTest.java` 외 | 유형별 숫자를 저장하고 읽으면 같다. 접수일 당일과 이후 종가는 쓰지 않는다. D4 경계 10일과 11일 |
| REQ-CLS-32, 33, REQ-BASE-44 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/classifier/DisclosureClassifyServiceIntegrationTest.java` | 원문을 읽은 뒤 CLASSIFIED와 이벤트. 호출 실패면 COLLECTED, 이벤트 없음. 읽기 실패면 UNCERTAIN으로 이어진다. 호출 중 DB 트랜잭션이 없다. OTHER는 호출하지 않는다 |
| REQ-BASE-47, 48, 49 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/classifier/ClassifyRecoveryIntegrationTest.java` | (D1=A) 정체 건 재발행, 3회까지는 재시도하고 4회째 FAILED와 알림, 접수일이 지난 건 FAILED, BACKFILLED 제외 |

기존 분류 통합 테스트 2개는 원문 호출이 생기므로 가짜 원문 출처를 끼운다. 기대값은 바꾸지 않는다.

## Deviation Log
- 뼈대: `domain/disclosure/{RightsIssueMethod, MarketCapRatio}.java`, `Disclosure.java`(`assignType`, `classify` 4개 인자, `retryOrFail`), `module/classifier/service/{RightsIssue, CbIssue, Buyback, SupplyContract}Parser.java`. 값만 있는 record와 enum은 그대로 둔다
- 복구 판단(3회, 접수일)을 `Disclosure.retryOrFail`에 두고 먼저 테스트로 옮겼다 - 이유: 기준 숫자가 REQ에 있는 상태 전이다
- "주주배정증자, 제3자배정증자"처럼 주주배정과 제3자배정이 함께 있으면 MIXED로 둔다 - 이유: REQ-CLS-14의 예외는 실권주 일반공모뿐이고, REQ-CLS-15가 두 방식 혼합을 MIXED로 정한다
- `client/dart/DartFailures.java`: `DartDisclosureSource`의 오류 변환을 옮겨 원문 client와 함께 쓴다 - 이유: 같은 status 표를 두 벌 두지 않는다
- `client/dart/DartDocumentProperties.java`: 초당 호출 수와 크기 상한을 `DartProperties`가 아니라 별도 설정(`client.dart.document`)에 - 이유: 기존 설정 테스트의 생성자를 바꾸지 않는다
- `module/classifier/service/DisclosureDetailParsers.java`: 파서 모음, 기동 검사, 파서 예외를 UNCERTAIN으로 바꾸는 곳
- `domain/disclosure/port/DisclosureRecoveryRepository.java`: 복구용 조회와 저장을 분류 저장소와 나눈 포트
- 시총 대비 비율은 퍼센트로 두고 소수 넷째 자리까지 반올림해 저장한다. 화면 표시 자릿수는 OQ-15에서 정한다
- 공급계약 본문 시작("1. 판매")을 못 찾으면 첫 칸부터 읽지 않고 UNCERTAIN으로 둔다 - 이유: 정정 전 값을 본문 값으로 잘못 읽는 것을 막는다
- 복구의 정체 기준은 4분, 주기는 5분이다 - 이유: 둘이 같으면 바로 다음 회차가 시간 차이로 건너뛴다
- `ClassifyCommandService`: 원문을 받은 뒤 공시를 다시 읽고 저장한다 - 이유: 받는 동안 복구나 다른 처리가 단계를 바꿀 수 있다
- `src/integrationTest/resources/application-test.yml`: DART 주소를 로컬로, 복구 주기를 1일로 - 이유: 테스트가 실제 DART를 부르거나 스케줄러가 테스트 공시를 건드리지 않게 한다
- 확인: 저장해 둔 실제 원문 200건에서 Java 파서와 `dart_probe.py`의 값이 모두 같았다(2027-01-01). UNCERTAIN은 3건(출자전환 2, 주주우선공모 1)이다
- 원문이 올라오는 시간 측정(구현 계획 7)은 #91로 나눴다 - 이유: 평일 장중에만 잴 수 있고 코드와 따로 할 수 있다(사용자 승인)
- 2027-01-01 (리뷰): logic 5건, security 1건(logic 1번과 같은 지적), 참고 1건을 반영했다(사용자 승인, 재리뷰 생략). 읽을 수 없는 금액 칸이 있으면 합계를 내지 않고 UNCERTAIN, 복구가 도중에 멈춰도 저장한 FAILED는 알림, 유형 배치가 유형을 바꾸면 상세를 비움, 공급계약 본문 제목을 "1. 판매ㆍ공급계약 내용, 구분"으로 좁힘, 호출 제한 대기가 끝나면 바로 실패로 처리, REQ-BASE-21을 WIP로
- `retry_count`는 단계가 넘어가도 0으로 돌아가지 않는다. 요약 단계 복구를 만들 때 단계별로 셀지 정한다
