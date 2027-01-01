# [PLAN-89] 과거 공시 세부 유형 채우기와 통계 재계산

> 이슈: #89 / 브랜치: feat/89-backfill-sub-types
> 요구사항: REQ-CLS-12~15, 30, REQ-STAT-12, 13, 15, 21, 22, 29, 36, REQ-BASE-44, REQ-PRE-01, REQ-GATE-07, 12

## 목표
과거 공시의 원문을 받아 세부 유형과 핵심 숫자를 채우고, 세부 유형별 통계를 만든다. 유상증자를 배정 방식별로 나눠 게이트 1의 조건(REQ-GATE-12)인 부호 재확인을 끝낸다.

## 확인한 사실 (2027-01-01, 로컬 백필 DB)
- 통계 표본과 오염 판정에 정정공시는 들어가지 않는다(REQ-STAT-11). 그래서 세부 유형은 원본 공시에만 필요하다. 이슈에 적은 유상증자 약 8,000건은 정정공시를 포함한 수이고, 원본은 2,358건이다

| 유형 | 원본 | 집계에 들어가는 사건 | 세부 유형 |
|---|---|---|---|
| 유상증자 | 2,358 | 1,326 | 제3자배정, 주주배정, 일반공모 |
| CB | 1,954 | 1,160 | 사모, 공모 |
| 자사주 | 2,602 | 2,012 | 직접, 신탁 |
| 주식소각 | 1,259 | 780 | 없음 |
| 무상증자 | 297 | 246 | 없음 |
| 공급계약 | 8,260 | 4,272 | 없음 |
| 대량보유 | 52,054 | 41,239 | 신규, 증가, 감소, 변동 없음 |

- 원본 공시의 원문은 접수번호로 받으므로 나중에 정정된 값이 섞이지 않는다(`research/dart/RESULT.md` 결론 2, REQ-STAT-13)
- `type_stat`은 지금 `sub_type = '-'`(유형 전체)만 만든다. 키와 조회에는 세부 유형 자리가 이미 있다. 마이그레이션은 필요 없다
- `disclosureClassifyJob`이 유형을 바꾸면 상세를 비우므로(PLAN-87), 그 공시는 이 배치의 대상으로 다시 잡힌다

## 영향 범위
- 신규: `backend/src/main/java/bayes/app/batch/detail/{DetailBackfillJobConfig, DetailBackfillTasklet, DetailBackfillProperties}.java`
- 신규: `backend/src/main/java/bayes/domain/disclosure/port/DisclosureDetailBackfillRepository.java`
- 수정: `backend/src/main/java/bayes/domain/disclosure/Disclosure.java`(백필 공시의 상세만 채우는 메서드), `backend/src/main/java/bayes/common/error/ErrorCode.java`와 `backend/src/main/java/bayes/client/dart/DartDocumentSource.java`(원문 없음을 점검, 연결 실패와 구분)
- 수정: `backend/src/main/java/bayes/persistence/{JdbcDisclosureRepository, sql/DisclosureSql, sql/StatsSql}.java`, `backend/src/main/resources/application.yml`
- 수정: `research/stats/{export.sh, types.py, aggregate.py, run.py, RESULT.md}`, `research/gate1/{literature.py, run.py, RESULT.md}`, `.claude/spec/requirements.md`

## 구현 계획
1. **common, client**: 원문 파일이 없다는 응답(013, 014)에 새 `ErrorCode.EXTERNAL_NOT_FOUND`를 쓴다. 재시도 가능은 그대로라 실시간 경로의 동작은 바뀌지 않는다
2. **domain**: `Disclosure.fillDetail(DisclosureDetail)` - BACKFILLED 공시만 받고 처리 단계는 그대로 둔다. 포트: 상세가 빈(`confidence IS NULL`) 백필 원본을 유형별로 접수번호 순으로 읽고, 상세만 저장한다
3. **persistence**: 위 포트 구현. `AGGREGATE_TYPE_STAT`에 세부 유형 행을 더한다. `'-'` 행의 값은 바뀌지 않는다 (REQ-STAT-15, 22)
4. **app.batch.detail**: `disclosureDetailBackfillJob types=RIGHTS_ISSUE+CB_ISSUE+BUYBACK run={값}`
   - 원문 호출과 파싱은 트랜잭션 밖, 저장은 건별 (REQ-BASE-44). 파서는 실시간과 같은 `DisclosureDetailParsers`를 쓴다
   - 상세가 채워진 공시는 대상에서 빠지므로 다시 돌리면 이어간다. 한 번 실행의 호출 상한(설정값 8,000)이나 DART 한도(020)에 닿으면 멈추고 남은 수를 알린다
   - 응답을 해석하지 못한 공시(깨진 ZIP 등)는 건너뛰고 수를 센다. 연결 실패가 재시도 뒤에도 이어지면 잡을 실패시킨다
5. **실행**: 로컬 백필 DB에서 배치를 돌린 뒤 `typeStatJob`. 사건별 수익률은 세부 유형과 무관해 다시 계산하지 않는다
6. **research**: 세부 유형을 넣어 Python으로 따로 집계해 비교(REQ-STAT-36), 배정 방식별 부호를 선행 연구와 비교(REQ-GATE-07). 창은 기존과 같은 1일, 5일에 출처 논문의 창을 더한다
7. **문서**: 추적표에 결과 기록. 게이트 1 조건을 충족했는지는 사용자가 판정한다 (REQ-GATE-12)

### 배정 방식별로 비교할 부호 (계산 전에 정함, REQ-GATE-07)

| 세부 유형 | 선행 연구 부호 | 출처 |
|---|---|---|
| 주주배정 | 음(-) | 장승현, 윤평식(2022, 기존 출처), 「주주배정 유상증자와 제3자 배정 유상증자 방식에 따른 기업특성과 자본시장의 반응」(경영교육연구 59, 2010.02). 뒤 논문의 표본은 2000~2007년 유가증권 140개 기업, 사건일은 결정보고서 제출일, +1일에 유의한 음(-) |
| 제3자배정 | 양(+) | 같은 경영교육연구 논문. 사건 당일 큰 폭의 양(+) |
| 일반공모 | 정하지 않음 | 공시일 반응을 배정 방식별로 나눠 본 국내 연구를 찾지 못했다. 기획의 예시는 음(-)이지만 출처가 없어 값만 싣고 세지 않는다 |

- 창: 기존과 같은 1일, 5일로 판정한다. 당일(CAR(0,0))과 CAR(-1,+1)은 참고로 함께 싣는다
- 경영교육연구 논문은 초록만 확인했다. 저자와 제3자배정의 유의성은 초록 페이지에 없어 확인하지 못했다

### 범위 밖
- 세부 유형 표본이 30건 미만일 때 유형 전체 통계로 대체할지(발송, 상세 화면에서 정한다), 화면과 메시지 표시
- 정정공시의 상세

## 결정 필요
- [x] D1. 채울 유형 - **확정(2027-01-01 사용자): A. 세부 유형이 있는 중요 공시 3종(유상증자, CB, 자사주) 6,914건** / B. 중요 공시 6종 16,730건(소각, 무상증자, 공급계약의 금액까지) / C. 대량보유까지 68,784건(5일 이상)
- [x] D2. 원문이 없는 과거 공시(014) - **확정(2027-01-01 사용자): A. UNCERTAIN으로 표시한다.** 유형 전체 통계에는 남고 세부 유형 통계에서만 빠진다 / B. 비워 둔다. 잡을 돌릴 때마다 다시 부른다
- [x] D3. 세부 유형 통계의 표본 - **확정(2027-01-01 사용자): A. CERTAIN만** / B. 세부 유형을 읽었으면 UNCERTAIN도 넣는다(회생채권 출자전환 등)
- [x] D4. 과거 공시의 시총 대비 비율 - **확정(2027-01-01 사용자): A. 비운다.** 현재 상장주식수(REQ-CLS-26)로 과거 시총을 내면 그 뒤의 증자, 분할이 섞인다 / B. 실시간과 같은 식으로 채운다

## 검증

> 먼저 테스트 확인: 완료 (2027-01-01)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-BASE-49, REQ-CLS-30 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/disclosure/DisclosureDetailFillTest.java` | 백필 공시는 상세만 바뀌고 단계는 그대로. 수집된 공시는 거절 |
| REQ-STAT-15, 21 | 교차검증 | 먼저 | `research/tests/stats/test_aggregate_sub_types.py` | 세부 유형별과 전체(`'-'`)를 함께 집계, 표본 29건과 30건, UNCERTAIN과 세부 유형이 없는 사건의 처리 |
| REQ-STAT-12, 15, 21, 22, 29 | 저장소 | 나중 | 기존 유형 통계 저장소 통합 테스트 | 세부 유형 행, `'-'` 행이 그대로, 사라진 키 삭제, 두 번 돌려도 같음 |
| REQ-BASE-44, REQ-STAT-29 | 배치 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/detail/DisclosureDetailBackfillJobIntegrationTest.java` | 정정공시와 이미 채운 공시 제외, 호출 상한에서 멈춘 뒤 이어가기, 원문 없음, 깨진 응답, 020, 트랜잭션 밖 호출 |
| REQ-CLS-33 | 계약 | 나중 | `backend/src/test/java/bayes/client/dart/DartDocumentSourceContractTest.java` | 013, 014는 EXTERNAL_NOT_FOUND이고 재시도 가능 |
| REQ-STAT-36 | 교차검증 | 나중 | `python -m stats.run` | 세부 유형을 포함한 visible 키의 평균 차이 0.1%p 이내 |

## Deviation Log

- 뼈대: `backend/src/main/java/bayes/domain/disclosure/Disclosure.java`의 `fillDetail`, `research/stats/aggregate.py`의 `aggregate_sub_types`
- `research/stats/aggregate.py`: 기존 `aggregate`의 키를 바꾸지 않고 함수를 따로 두었다 - 이유: 게이트 1 근거(`gate1`)와 확인받은 기존 테스트가 이 키를 쓴다
- `DetailBackfillJobConfig`: 인자의 유형 구분자를 쉼표가 아니라 `+`로 했다 (`types=RIGHTS_ISSUE+CB_ISSUE+BUYBACK`) - 이유: Spring Batch가 `key=값,파라미터타입`에서 쉼표 뒤를 타입으로 읽는다
- `DetailBackfillTasklet`: 해석하지 못한 응답이 10번 이어지면 잡을 실패시킨다 - 이유: 응답 모양이 통째로 바뀌었을 때 호출 한도를 다 쓰지 않기 위해서다
- `DisclosureSql.UPDATE_DETAIL`: 저장할 때 유형도 조건에 넣는다 - 이유: 유형 재계산 배치는 버전을 올리지 않아 버전만으로는 유형이 바뀐 것을 모른다

## 실행 결과 (2027-01-01, 로컬 백필 DB)

- 원문 6,914건을 모두 받았다. 원문이 없거나 해석하지 못한 응답은 0건, 시간은 약 23분(초당 약 5건)
- UNCERTAIN 101건: 자금 금액 없음 60, 취득 금액 없음 22, 증자방식을 하나로 정할 수 없음 16, 취득 금액 칸 없음 3
- `type_stat` 164행(유형 전체 84, 세부 유형 80). 유형 전체 값은 전과 같다(차이 1e-12 이하, 덧셈 순서)
- 교차검증: 유형 전체 84개, 세부 유형 68개 키 모두 차이 0.000000%p (`research/stats/RESULT.md`)
- 배정 방식별 부호: 주주배정 음, 제3자배정 양으로 선행 연구와 같다 (`research/gate1/RESULT.md`)
- 1일 창에서 빠진 사건: 제3자배정 1,028건 중 143건(141건은 D0나 다음 날 거래량 0, 2건은 원인 미확인), 주주배정 205건 중 6건, 일반공모 53건 중 2건
- 게이트 1 조건(REQ-GATE-12) 판정: 충족 (2027-01-01, 사용자)

## 리뷰 반영 (2027-01-01)

- `DetailBackfillTasklet`: 원문 없음 건수를 잡이 끝나거나 멈출 때 관리자에게 알린다
- `DetailBackfillJobParameters`: 구분자만 있는 유형 인자(`types=+`)를 실행 전에 거절한다
- `research/gate1/run.py`: 저장 파일 이름을 바꿔 세부 유형이 없는 예전 계산 결과를 읽지 않는다
