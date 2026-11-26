# [PLAN-48] 공시 1차 유형 분류와 유형 테이블

> 이슈: #48 / 브랜치: feat/48-disclosure-type-classify
> 요구사항: REQ-CLS-01, REQ-CLS-02, REQ-CLS-03, REQ-CLS-04, REQ-CLS-05, REQ-CLS-06, REQ-CLS-07, REQ-CLS-08, REQ-CLS-09, REQ-CLS-10, REQ-CLS-35, REQ-COL-25, REQ-DB-03, REQ-DB-06, REQ-BASE-40, REQ-BASE-41, REQ-BASE-42, REQ-BASE-43, REQ-BASE-46, REQ-BASE-49, REQ-BASE-52, REQ-STAT-31

## 목표
`disclosure_type` 테이블을 유형 정규식과 중요 여부의 단일 출처로 두고, `report_nm`으로 1차 유형(`type_code`)을 정한다.
실시간 수집분은 수집 이벤트를 받아 분류하고 CLASSIFIED로 넘긴다. 이미 쌓인 공시(백필분 포함)에는 배치로 유형을 붙여 게이트 1 통계가 유형별 표본과 오염 판정(REQ-STAT-11)에 쓰게 한다. 세부 유형과 핵심 숫자는 상세 파서 이슈에서 한다.

## 사전 조사 (2026-11-27, 로컬 백필 168,714건, 2025-02-28 ~ 2026-11-25)
명세 문구(부분 일치)만으로는 갈리는 제목이 실제로 있다. 정규식은 제목 전체를 기준으로 쓰고 아래를 테스트로 고정한다.
- 정정 머리말: `[기재정정]`, `[첨부정정]`, `[연장결정]` 등이 붙은 같은 제목이 많다(공급계약 3,922건, 유상증자 2,221건). 유형은 그대로 붙인다(정정 여부는 `is_correction`이 이미 가짐, REQ-CLS-35)
- 자회사, 종속회사 공시: `유상증자결정(종속회사의주요경영사항)` 412건, `단일판매ㆍ공급계약체결(자회사의주요경영사항)` 608건, `주식소각결정(자회사의주요경영사항)` 46건 → OTHER (D3)
- `주요사항보고서(유무상증자결정)` 46건: 부분 일치면 "무상증자결정"이 들어 있어 BONUS_ISSUE로 잡힌다 → OTHER (D4)
- 자율공시: `단일판매ㆍ공급계약체결(자율공시)` 884건. 명세 문구에 맞고 회사 자신의 계약이라 SUPPLY_CONTRACT에 넣는다
- 대량보유: `(일반)` 14,093건(2,217종목), `(약식)` 5,857건(1,463종목). 21개월에 약 2만 건이라 is_important를 false로 둔다 (D1)
- 이름이 비슷하지만 다른 공시: `자기주식취득신탁계약해지결정`, `자기전환사채매도결정`, `전환사채(해외전환사채포함)발행후만기전사채취득`, `단일판매ㆍ공급계약해지`, `권리락(무상증자)`, `주권매매거래정지(단일판매공급계약)`, `유상증자최종발행가액확정`은 OTHER

## 영향 범위
- 신규: `src/main/resources/db/migration/V4__classifier.sql` - `disclosure_type`(7종 + OTHER 시드), `disclosure.type_code` 외래키, 정정 원 공시 조회 인덱스
- 신규: `src/main/java/bayes/domain/disclosure/{DisclosureTypeCode, DisclosureTypeRule, DisclosureClassifier}.java` - 유형 enum, 규칙, 판정
- 수정: `src/main/java/bayes/domain/disclosure/ProcessingStage.java` - 허용 전이
- 수정: `src/main/java/bayes/domain/disclosure/Disclosure.java` - type_code, original_rcept_no, version 매핑과 `classify` 상태 전이
- 신규: `src/main/java/bayes/domain/event/DisclosureClassifiedEvent.java`
- 신규: `src/main/java/bayes/domain/disclosure/port/DisclosureTypeRepository.java`. 수정: `DisclosureRepository.java` - 단건 조회, 버전 조건 갱신, 원 공시 조회, 유형 배치용 키셋 조회와 일괄 갱신
- 신규, 수정: `src/main/java/bayes/persistence/{JdbcDisclosureTypeRepository, JdbcDisclosureRepository}.java`, `persistence/sql/{DisclosureTypeSql, DisclosureSql}.java`
- 신규: `src/main/java/bayes/module/classifier/{service, listener}/` - 분류 서비스, 수집 이벤트 리스너
- 신규: `src/main/java/bayes/app/server/config/AsyncConfig.java` - `@EnableAsync`, 가상 스레드 실행기, MDC 전달
- 수정: `src/main/java/bayes/app/server/ServerApplication.java` - `bayes.module.classifier` 스캔
- 신규: `src/main/java/bayes/app/batch/classify/` - `disclosureClassifyJob`. 수정: `BatchApplication` 잡 목록
- 수정: `.claude/spec/requirements.md` - DB-03 마이그레이션 번호(V4 분류, 통계 이후 한 칸씩), CLS-03, CLS-06, CLS-07, CLS-08에 D3, D4 제외 조건, is_important 값(D1), CLS-33에 "CLASSIFIED 전이는 상세 파서 이슈에서 상세 호출 뒤로 옮긴다"

## 구현 계획
> 의존 방향 순서. 먼저 쓸 테스트가 부르는 공개 API만 시그니처까지.

1. **migration**: `V4__classifier.sql` (REQ-DB-03, REQ-DB-06, REQ-CLS-01, REQ-CLS-10)
   - `disclosure_type`: type_code varchar(32) PK CHECK(enum 이름), label_ko, name_regex(OTHER만 NULL, CHECK로 강제), is_important, enabled
   - 시드 8행. 정규식은 공백을 지운 제목 전체에 맞춘다(앞의 정정 머리말 하나 허용). is_important는 6종 true, MAJOR_STAKE와 OTHER false (D1). 7종 모두 enabled
   - `disclosure.type_code` → `disclosure_type` 외래키(V2에서 미룬 것). 지금 행은 모두 NULL이라 검증 비용이 작다
   - 인덱스 `(corp_code, type_code, rcept_no)`: 정정 공시의 원 공시 조회(REQ-COL-25)
   - 번호: REQ-DB-03은 V4를 통계에 배정했지만 Flyway는 뒤 번호를 먼저 적용하면 앞 번호를 받지 않는다. 분류를 V4로 하고 통계 이후를 한 칸씩 민다
2. **domain**: 판정 (REQ-CLS-01 ~ REQ-CLS-10)
   - `enum DisclosureTypeCode { RIGHTS_ISSUE, CB_ISSUE, BUYBACK, STOCK_CANCEL, BONUS_ISSUE, SUPPLY_CONTRACT, MAJOR_STAKE, OTHER }`
   - `record DisclosureTypeRule(DisclosureTypeCode code, String nameRegex, boolean important, boolean enabled)`
   - `DisclosureClassifier.of(List<DisclosureTypeRule> rules)`: OTHER가 정확히 한 번, OTHER만 정규식 NULL이 아니면 `BayesException(INVALID_INPUT)`. 정규식은 이때 한 번 컴파일
   - `DisclosureClassifier.classify(String reportNm): DisclosureTypeCode`: 공백을 지운 제목에 enabled 규칙을 맞춘다. 하나만 맞으면 그 유형, 없거나 둘 이상이면 OTHER
3. **domain**: 처리 단계와 분류 전이 (REQ-BASE-46, REQ-BASE-43, REQ-CLS-35)
   - `ProcessingStage.canTransitionTo(ProcessingStage next): boolean`. 허용: COLLECTED → CLASSIFIED, CLASSIFIED → SUMMARIZED, SUMMARIZED → COMPLETED, COLLECTED, CLASSIFIED, SUMMARIZED → FAILED. COMPLETED, FAILED, BACKFILLED에서는 어디로도 못 간다
   - `ProcessingStage.transitionTo(ProcessingStage next): ProcessingStage` - 허용되지 않으면 `BayesException(ILLEGAL_STATE_TRANSITION)`(없으면 ErrorCode에 추가)
   - `Disclosure.classify(DisclosureTypeCode type, String originalRceptNo, Clock clock)`: 단계를 CLASSIFIED로, `stage_updated_at`을 지금으로, 유형과 원 공시를 넣는다. 전이 검사는 `transitionTo`
   - `Disclosure`에 `typeCode`, `originalRceptNo`, `version` 필드. 조회 결과에서 다시 만드는 정적 팩터리는 구현에서 정한다
   - `record DisclosureClassifiedEvent(String rceptNo, boolean notify)`: notify = 정정이 아님 (REQ-CLS-35)
4. **persistence** (REQ-BASE-43, REQ-COL-25, REQ-STAT-31)
   - `JdbcDisclosureTypeRepository.findAll()`
   - `JdbcDisclosureRepository`: `findByRceptNo`, 버전 조건 갱신(`WHERE rcept_no = ? AND version = ?`, version + 1. 0행이면 false), 원 공시 조회(같은 corp_code, 같은 type_code, 정정 아님, 접수번호가 더 앞선 것 중 가장 늦은 것), 유형 배치용 키셋 조회(`rcept_no > ?` 순서, 청크 크기 설정값)와 `batchUpdate`(값이 같으면 쓰지 않음, `IS DISTINCT FROM`)
5. **module/classifier** (REQ-BASE-40, REQ-BASE-41, REQ-BASE-42, REQ-BASE-49, REQ-COL-25, REQ-CLS-35)
   - `listener/DisclosureCollectedListener`: `@Async` + `@TransactionalEventListener(AFTER_COMMIT)`, 서비스 호출만
   - `service/DisclosureClassifyService.classify(String rceptNo)` `@Transactional`: 공시를 읽고 COLLECTED가 아니면 아무것도 하지 않는다(재전달, BACKFILLED 포함). 규칙을 읽어 판정하고, 정정이면서 OTHER가 아니면 원 공시를 찾는다(없으면 null, 분류는 그대로). 버전 조건으로 저장하고 같은 트랜잭션 안에서 `DisclosureClassifiedEvent`를 발행한다. 버전 충돌이면 이벤트 없이 경고 로그(다른 처리가 이미 넘김)
   - 규칙은 호출마다 읽는다(8행). 테이블이 단일 출처라 캐시 무효화를 따로 두지 않는다
   - `DisclosureClassifiedEvent`를 받는 쪽은 아직 없다(요약 이슈)
6. **app/server**: `AsyncConfig` - `@EnableAsync`, 가상 스레드 실행기, `MdcTaskDecorator`로 MDC 전달 (REQ-BASE-40, REQ-BASE-52, ADR-0003). `ServerApplication` 스캔에 `bayes.module.classifier`
7. **batch/classify**: `disclosureClassifyJob` (REQ-CLS-01, REQ-STAT-31)
   - 시작할 때 규칙을 읽어 판정기를 만들고, 공시 전체를 접수번호 순 청크로 읽어 유형을 다시 계산해 바뀐 행만 쓴다. 처리 단계와 버전은 바꾸지 않는다(유형만 채우는 보정)
   - 정규식을 바꾼 뒤 다시 돌리면 그대로 반영되고, 같은 규칙이면 결과가 같다. 같은 파라미터 재실행은 `run={아무 값}`(#46과 같음)
   - 끝에 유형별 건수를 로그로 남기고, 실패하면 `BatchJobAlertListener`로 알린다

### 범위 밖
- 복구 스케줄러(REQ-BASE-47, REQ-BASE-48): 복구 대상 나이 상한(OQ-12)이 열려 있다. 정체된 COLLECTED 건은 복구 이슈에서 다시 태운다
- 상세 API 호출, 세부 유형, 핵심 숫자, UNCERTAIN(REQ-CLS-12 ~ 34): 상세 파서 이슈. 그때 CLASSIFIED 전이를 상세 호출 뒤로 옮긴다(REQ-CLS-33)
- 백필분의 정정 원 공시 연결: 게이트 1 통계는 `is_correction`으로 정정을 가른다. 필요하면 통계 이슈에서 정한다

## 결정 필요
> 2026-11-27 사용자 결정: D1, D3, D4 추천안, D2 B
- [x] D1. 유형별 `is_important` - A. 7종 모두 true / **B. MAJOR_STAKE만 false, 나머지 6종 true**. 대량보유는 21개월에 약 2만 건이라 중요 공시로 두면 오염 판정(STAT-11)이 표본을 크게 줄이고 채널 발송(SND-01) 대상 대부분이 대량보유가 된다. 대량보유 통계는 is_important와 별개로 낸다
- [x] D2. 이번 이슈의 실시간 경로 범위 - A. 테이블, 판정기, 전체 유형 배치까지 / **B. 분류 리스너, CLASSIFIED 전이, 이벤트 인프라(REQ-BASE-40 ~ 43, 46, 52), 정정 원 공시 연결(REQ-COL-25)까지**. CLASSIFIED 전이는 상세 파서 이슈에서 상세 호출 뒤로 옮긴다(REQ-CLS-33)
- [x] D3. 자회사, 종속회사의 주요경영사항 공시 - **A. OTHER** / B. 모회사 유형에 포함. 사건의 주체가 자회사이고, 시총 대비 비율(CLS-26)이 모회사 기준이 되어 뜻이 달라진다
- [x] D4. `유무상증자결정` - **A. OTHER** / B. RIGHTS_ISSUE / C. BONUS_ISSUE. 두 사건이 섞여 어느 유형의 선행 연구 부호와도 맞지 않는다

## 검증

> 먼저 테스트 확인: 완료 (2026-11-27)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-CLS-01 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/DisclosureClassifierTest.java` | 규칙 하나만 맞으면 그 유형. 아무것도 안 맞으면 OTHER. 두 유형이 맞으면 OTHER. enabled=false 규칙은 맞아도 무시. 제목의 공백(`주요사항보고서 (유상증자결정)`)을 지우고 맞춘다 |
| REQ-CLS-10 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/DisclosureClassifierTest.java` | OTHER 규칙이 없거나 둘이면 거절. OTHER에 정규식이 있거나 다른 유형에 정규식이 없으면 거절 |
| REQ-BASE-46 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/ProcessingStageTest.java` | 허용 전이 6개는 통과. COLLECTED → SUMMARIZED(건너뜀), CLASSIFIED → COLLECTED(역행), BACKFILLED, COMPLETED, FAILED에서 나가는 전이는 `ILLEGAL_STATE_TRANSITION` |
| REQ-BASE-46, REQ-CLS-35 | 단위 | 먼저 | `src/test/java/bayes/domain/disclosure/DisclosureClassifyTest.java` | COLLECTED 공시를 분류하면 CLASSIFIED, 유형과 원 공시가 들어가고 단계 변경 시각이 주입한 Clock 시각. BACKFILLED, CLASSIFIED 공시 분류는 거절 |
| REQ-DB-06, REQ-CLS-10 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcDisclosureTypeRepositoryIntegrationTest.java` | 시드 8행, OTHER만 정규식 NULL, is_important는 MAJOR_STAKE, OTHER만 false, CHECK에 없는 type_code 거절, `disclosure.type_code` 외래키가 없는 유형 거절 |
| REQ-CLS-02 ~ REQ-CLS-09 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/DisclosureTypeSeedIntegrationTest.java` | 마이그레이션 시드로 만든 판정기에 사전 조사의 실제 제목: 유형별 정상, 정정 머리말 붙은 것은 같은 유형, 자율공시 공급계약은 SUPPLY_CONTRACT, 자회사, 종속회사, 유무상증자(D3, D4)와 이름이 비슷한 7개는 OTHER, 대량보유 일반, 약식은 MAJOR_STAKE |
| REQ-BASE-43, REQ-COL-25, REQ-STAT-31 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/JdbcDisclosureRepositoryIntegrationTest.java` | 버전이 다르면 갱신 false. 원 공시는 같은 회사, 같은 유형, 정정 아님 중 가장 늦은 앞선 접수번호(다른 회사, 다른 유형, 정정은 제외). 키셋 조회가 청크 경계에서 빠지거나 겹치지 않는다. 값이 같으면 갱신 수 0 |
| REQ-BASE-40, REQ-BASE-41, REQ-CLS-35 | 통합 | 나중 | `src/integrationTest/java/bayes/module/classifier/DisclosureClassifyFlowIntegrationTest.java` | 수집 저장이 커밋된 뒤 다른 스레드에서 분류되어 CLASSIFIED와 유형이 남고 `DisclosureClassifiedEvent`가 한 번 나간다(정정이면 notify=false). 수집 트랜잭션이 롤백되면 분류되지 않는다 |
| REQ-BASE-42, REQ-BASE-49 | 통합 | 나중 | `src/integrationTest/java/bayes/module/classifier/DisclosureClassifyServiceIntegrationTest.java` | 같은 접수번호를 두 번 넘기면 두 번째는 아무것도 하지 않는다(이벤트 1회). BACKFILLED 공시는 건드리지 않는다. 정정 공시는 원 공시와 이어지고, 원 공시가 없으면 이어지지 않은 채 CLASSIFIED |
| REQ-BASE-43 | 통합 | 나중 | `src/integrationTest/java/bayes/module/classifier/DisclosureClassifyServiceIntegrationTest.java` | 읽은 뒤 다른 쪽이 버전을 올리면 저장하지 않고 이벤트도 없다 |
| REQ-BASE-52 | 통합 | 나중 | `src/integrationTest/java/bayes/app/server/AsyncConfigIntegrationTest.java` | 비동기 리스너 안에서 발행 쪽 MDC 값이 보인다 |
| REQ-CLS-01, REQ-STAT-31 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/classify/DisclosureClassifyJobIntegrationTest.java` | 청크 크기보다 많은 공시에 유형이 붙고 처리 단계, 버전은 그대로. 다시 실행해도 같다. 규칙의 정규식을 바꾸고 다시 실행하면 바뀐 행만 갱신 |
| REQ-DB-03 | 통합 | 나중 | `src/integrationTest/java/bayes/app/batch/BatchApplicationIntegrationTest.java` | 잡 목록에 `disclosureClassifyJob` 추가 |

## Deviation Log
- 뼈대: `src/main/java/bayes/domain/disclosure/DisclosureClassifier.java`, `src/main/java/bayes/domain/disclosure/ProcessingStage.java`(`canTransitionTo`, `transitionTo`), `src/main/java/bayes/domain/disclosure/Disclosure.java`(`classify`, 필드 `typeCode`, `originalRceptNo`, `version`), `src/main/java/bayes/domain/event/DisclosureClassifiedEvent.java`(`from`). `DisclosureTypeCode`, `DisclosureTypeRule`은 값만 있어 그대로 둔다
- 먼저 테스트가 정한 공개 API: 정규식은 `find`로 맞춘다(앵커는 시드 정규식이 정한다). `DisclosureClassifiedEvent.from(Disclosure)`가 notify 값을 정한다
- `DisclosureClassifiedEvent`의 `notify` → `notifiable` - 이유: `Object.notify()`와 겹쳐 record 컴포넌트 이름으로 쓸 수 없다(컴파일 오류). REQ-CLS-35 문구를 같이 바꾼다
- `ILLEGAL_STATE_TRANSITION`(COM-002)은 `ErrorCode`에 이미 있다
- `src/main/java/bayes/domain/disclosure/port/{DisclosureClassificationRepository, DisclosureTypeAssignmentRepository}.java`: `DisclosureRepository`에 메서드를 더하지 않고 포트를 둘 나눴다 - 이유: `CollectRoundServiceTest`(#25)의 가짜 저장소가 `DisclosureRepository`를 구현해 기존 테스트를 고쳐야 한다. 실시간 분류와 유형 배치가 쓰는 메서드도 다르다. 구현은 `JdbcDisclosureRepository` 하나
- `src/main/java/bayes/persistence/JdbcDisclosureRepository.java`: 단건 조회, 버전 조건 갱신을 JPA가 아니라 JDBC로 - 이유: 클래스패스에 JPA 구현이 없고 기존 공시 저장도 JDBC다. `@Version`은 매핑 표시로 두고, 버전 검사는 `WHERE version = :version`과 `version + 1`로 한다
- `src/main/java/bayes/domain/disclosure/{Disclosure.restore, DisclosureState}`: 저장소에서 다시 만드는 팩터리와 저장 상태 record
- `src/main/java/bayes/domain/disclosure/DisclosureTitle.java`: 유형 배치가 읽는 (접수번호, 보고서명) record
- `src/main/java/bayes/module/classifier/service/ClassifyCommandService.java`: 계획의 `DisclosureClassifyService` 대신 규칙(`common.md`)의 `CommandService` 이름
- `Disclosure.classify`: 유형이 null이면 `INVALID_INPUT`. `DisclosureClassifier.of`: 같은 유형 중복과 컴파일 안 되는 정규식도 `INVALID_INPUT`
- `src/main/java/bayes/app/server/config/AsyncConfig.java`: `AsyncConfigurer`로 가상 스레드 `SimpleAsyncTaskExecutor`와 MDC 전달 데코레이터(내부 클래스). 비동기 리스너 예외는 로그로 남긴다(복구는 복구 스케줄러 이슈)
- `src/main/java/bayes/app/batch/classify/DisclosureClassifyJobConfig.java`: `run` 파라미터를 필수로 받는다 - 이유: 파라미터가 없으면 두 번째 실행이 "이미 완료"로 거절된다. 같은 run 값이면 멈춘 접수번호부터 이어간다. 청크 크기는 `classify-batch.chunk-size`(기본 1000)
- `DisclosureClassifyTasklet`: 유형별 건수는 그 실행에서 센 값만 로그에 남긴다(재시작 전 건수는 빠진다)
- 나중 테스트에서 고칠 것: `BatchApplicationIntegrationTest`의 잡 목록이 6개가 된다
- 시드 점검(2026-11-27, 로컬 432,196건, Postgres 정규식): 유형별 매칭과 OTHER 목록이 사전 조사와 D1, D3, D4대로 갈렸다. 자회사의 자기주식 취득(`...(자기주식취득결정)(자회사의주요경영사항)`)도 D3대로 OTHER
- 나중 테스트(2026-11-27): `src/integrationTest/resources/application-test.yml`에 Hikari 풀 4 - 이유: 테스트 컨텍스트가 `@Import` 조합마다 따로 캐시되어 각자 풀(기본 10)을 잡는데, 이번에 컨텍스트가 5개 늘어 Postgres 연결 한도(100)를 넘었다(`too many clients already`)
- 나중 테스트: `DisclosureFixtureSaver`(integrationTest)와 `RawDisclosureFixture.회사_공시` 추가. 계획의 `DisclosureClassifyServiceIntegrationTest`는 서비스 이름이 바뀌었어도 파일 이름을 계획대로 뒀다
- REQ 상태: CLS-01, CLS-10, CLS-35, COL-25, DB-06, BASE-40 ~ 43, BASE-46, BASE-52는 DONE. BASE-49는 분류 경로만 확인해 WIP(복구, 요약, 발송 경로가 아직 없다). CLS-02 ~ 09는 검증 방법이 골든(CLS-36, 140건)이고 상세 파서가 남아 TODO
- 범위 밖으로 둔 것: ArchUnit `allowEmptyShould` 제거(REQ-ARCH-14)는 모듈 경계 규칙 변경이라 이 이슈에서 건드리지 않았다
