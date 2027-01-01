# [PLAN-88] 주식소각, 무상증자, 대량보유 상세 파서

> 이슈: #88 / 브랜치: feat/88-remaining-detail-parsers
> 요구사항: REQ-CLS-02, 06, 07, 09, 18, 22, 23, 25, 28, 29, 30, 38, REQ-BASE-08, REQ-DB-19

## 목표
#87의 원문 파서에 나머지 3종을 더해 7개 유형 모두 세부 유형과 핵심 숫자를 저장한다. 파서가 빠진 유형이 있으면 기동이 실패하게 한다.

## 확인한 사실
#84 표본 10건씩에 더해 2027-01-01에 40건씩 더 받았다(118회 호출). 120건 중 118건을 받았다.

- **원문 파일이 없는 공시가 있다.** 무상증자 2건(20211216000430, 20220804000269)은 `status` 014 "파일이 존재하지 않습니다"가 왔다. `RESULT.md`의 "받지 못한 공시가 없다"를 고친다. client는 이미 014를 재시도 가능으로 본다(PLAN-87)
- **주식소각:** 40건 중 2건은 보통주식이 "-"이고 종류주식만 있다(20250828800498, 20261015800723). 소각예정금액은 40건 모두 있다. 정정공시의 정정 전후 표에는 "1. 소각할 주식의 종류와 수_보통주식(주)"처럼 제목이 더 긴 칸이 있어, 제목 전체가 맞는 칸만 본문 시작으로 본다. "발행주식 총수" 밑에도 같은 "보통주식(주)" 라벨이 있어 본문에서 처음 나오는 것을 읽는다
- **무상증자:** 받은 38건 모두 보통주 배정 수가 있고, 4건은 기타주도 있다. 코드는 문서마다 한 번씩 나온다
- **대량보유:** "신규" 5건 중 2건은 직전 비율이 있다(4.91 → 5.10, 4.10 → 5.76. 5% 미만에서 넘어온 경우). 나머지 3건은 "-"다. 신규가 아닌 35건은 모두 직전 비율이 있다. 비율이 같은 15건의 보고구분은 "변경" 12건, "변동" 3건이다
- 전용 API(`majorstock`)는 직전 비율이 없는 신규 보고의 증감에 보유비율을 그대로 넣는다 (D2)

## 영향 범위
- 신규: `backend/src/main/java/bayes/domain/disclosure/{StockCancelFacts, BonusIssueFacts, MajorStakeFacts}.java`
- 수정: `backend/src/main/java/bayes/domain/disclosure/{DisclosureFacts, DisclosureSubType}.java` - 3종, INCREASE, DECREASE, NEW, UNCHANGED
- 신규: `backend/src/main/java/bayes/module/classifier/service/{StockCancel, BonusIssue, MajorStake}Parser.java`
- 수정: `DisclosureDetailParsers.java`(예외 목록은 OTHER만), `persistence/DisclosureFactsJson.java`
- 수정: `.claude/spec/requirements.md`, `research/dart/RESULT.md`(종류주식 라벨, 추가 표본, 014)
- 마이그레이션 없음

## 구현 계획
1. **domain** (REQ-CLS-18, 22, 23, 25, REQ-DB-19)
   - `StockCancelFacts(amount, commonShares, otherShares)`, `BonusIssueFacts(commonPerShare, otherPerShare)`, `MajorStakeFacts(holdingPercent, previousPercent, changePoint)`
   - 시총 대비 비율은 두지 않는다. REQ-CLS-22, 23, 25에 없다
2. **module/classifier/service** (REQ-CLS-06, 07, 09, 28~30)
   - 주식소각: 소각예정금액과 주식 수(보통주, 종류주 중 하나 이상)가 필수다
   - 무상증자: 1주당 배정 수(보통주, 기타주 중 하나 이상)가 필수다
   - 대량보유: 보고구분이 "신규"면 NEW. 아니면 직전과 이번 비율을 비교해 INCREASE, DECREASE, UNCHANGED. 이번 비율이나 보고구분이 없거나, 신규가 아닌데 직전 비율이 없으면 UNCERTAIN. 증감은 이번 - 직전(퍼센트포인트)
   - 값이 적혀 있는데 읽을 수 없는 칸이 있으면 UNCERTAIN (#87과 같다)
   - `DisclosureDetailParsers`: OTHER를 뺀 7종에 파서가 하나씩 있어야 기동한다 (REQ-BASE-08)
3. **persistence**: 3종 숫자 저장과 조회 (REQ-DB-19)

### 범위 밖
- 과거 공시에 세부 유형을 채우고 통계를 다시 내는 것(#89), 원문이 올라오는 시간 측정(#91), 유형별 20건 골든셋(REQ-CLS-36)

## 결정 필요
- [x] D1. 종류주식 소각 수 - **확정(2027-01-01 사용자): A. 보통주와 종류주를 따로 저장한다** / B. 보통주만 저장한다. 종류주만 소각한 공시(40건 중 2건)는 UNCERTAIN이 된다 / C. 더해서 하나로 저장한다. 값이 다른 주식을 섞게 된다
- [x] D2. 직전 비율이 없는 신규 보고의 증감 - **확정(2027-01-01 사용자): A. 비운다.** 5% 미만일 때는 보고 의무가 없어 직전 보유가 0이었는지 알 수 없다 / B. 보유비율을 그대로 넣는다(DART 전용 API와 같은 방식)

## 검증

> 먼저 테스트 확인: 완료 (2027-01-01)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-CLS-06, 07, 09, 18, 22, 23, 25, 28 | 골든 | 먼저 | `backend/src/test/java/bayes/module/classifier/service/RemainingDetailParserTest.java` | 커밋한 실제 원문 3개의 세부 유형과 숫자 |
| REQ-CLS-18, 25 | 단위 | 먼저 | 위와 같음 | 증가, 감소, 같음, 신규(직전 없음, 직전 있음). 소수 둘째 자리 0.01 차이도 증가, 감소로 나눈다 |
| REQ-CLS-28, 29, 30 | 단위 | 먼저 | 위와 같음 | 종류주만 소각, 정정 전후 표, 발행주식 총수와 섞이지 않음, 필수 숫자 누락, 보고구분 누락, 읽을 수 없는 칸, 빈 문서 |
| REQ-BASE-08 | 단위 | 나중 | `backend/src/test/java/bayes/module/classifier/service/DisclosureDetailParsersTest.java` | 7종이 모두 있으면 기동, 하나라도 빠지면 실패, OTHER는 읽지 않음 |
| REQ-DB-19 | 저장소 | 나중 | `backend/src/integrationTest/java/bayes/persistence/JdbcDisclosureRepositoryIntegrationTest.java` | 3종 숫자를 저장하고 읽으면 같다 |
| REQ-CLS-33 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/classifier/DisclosureClassifyServiceIntegrationTest.java` | 무상증자도 원문을 읽은 뒤 CLASSIFIED. OTHER만 원문을 부르지 않는다 |

## Deviation Log

- 뼈대: `backend/src/main/java/bayes/module/classifier/service/{StockCancel, BonusIssue, MajorStake}Parser.java`. 빈으로 등록하면 기동 확인에 걸리므로 `@Component`는 구현할 때 붙인다
- `MajorStakeFacts.of`: 증감은 두 비율에서 계산하므로 파서가 아니라 record의 팩토리에 두었다 - 이유: 세 값이 서로 어긋나지 않게 한다
- 실제 원문 146건(#84 표본과 추가 표본, 겹친 것 제외)에서 Java 파서와 파이썬으로 따로 읽은 값이 모두 같고, UNCERTAIN은 없었다
- `REQ-CLS-37`(7종 중 4종부터 구현)은 이번에 나머지 3종까지 끝나 더 쓸 일이 없다. 행은 그대로 둔다
- 2027-01-01 (리뷰): logic 통과(낮음 1건), security 사용자 결정 필요 1건. 종류주식과 기타주식 칸만 읽을 수 없는 경우의 테스트를 `DisclosureCellsTest`에 더했다. 원문이 끝내 없는 공시(014)는 지금처럼 FAILED와 관리자 알림으로 둔다(사용자 결정). 새 공시에서도 생기는지는 #91에서 확인하고, 과거 공시의 처리는 #89에서 정한다
