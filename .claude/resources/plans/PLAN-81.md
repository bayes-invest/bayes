# [PLAN-81] 공시가 없는 날의 이유와 휴장일 안내

> 이슈: #81 / 브랜치: feat/81-no-disclosure-day
> 요구사항: REQ-WEB-38, REQ-DATA-16, REQ-WEB-24, REQ-WEB-25, REQ-WEB-29, REQ-WEB-34, REQ-WEB-35, REQ-DB-03, REQ-DIS-15

## 목표
공시가 없는 날, 그 이유와 다음 접수일, 다가오는 휴장일을 보여 고장 난 화면처럼 보이지 않게 한다. 확정 시안은 `docs/design/mockups/disclosure-list-empty.html`(E2)다.

## 확인한 사실 (2026-12-24)
- 특일 정보 `getRestDeInfo`는 기존 `DATA_GO_KR_API_KEY`로 되고, 조회한 2021~2028년이 모두 왔다
- 대체공휴일, 임시공휴일, 선거일이 들어 있다. 노동절은 2026년부터만 있다. 2023~2025년 노동절은 응답에 없지만 공시도 0건이었다
- 로컬 공시 기록 기간의 평일 공휴일 74일은 모두 공시 0건이다
- 연말 휴장일은 응답에 없다. 최근 5년은 모두 그해 마지막 평일이었고, 그날 주요 공시는 51~99건 올라왔다
- 이름이 시안과 다르다: "1월1일", "기독탄신일", "대체공휴일(설날)", 설날과 추석은 사흘이 모두 같은 이름
- 하루에 이름이 둘일 수 있다(2025-05-05 어린이날과 부처님오신날, 2028-10-03 개천절과 추석)

## 영향 범위
- 신규: `domain/calendar` - 휴일, 이름 정리, 접수일과 휴장일 판정, 포트
- 신규: `client/publicdata/PublicDataHolidaySource` - 특일 정보 호출. 인증키, 재시도, 호출 한도, 오류 해석은 기존 공공데이터포털 client와 함께 쓴다
- 신규: `persistence/JdbcHolidayRepository`, `V5_2__holiday.sql`
- 신규: `app/batch/holiday` - `holidayJob`
- 신규: `module/web`의 `GET /api/closures`
- 신규: `frontend/src/components`의 이번 달 달력, 이유, 다가오는 휴장일. `frontend/src/lib/closures.ts`
- 수정: `frontend/src/components/disclosure-feed.tsx`, `src/app/page.tsx`, `src/mocks/server.ts`, `DESIGN.md`(이름 표기), `requirements.md`

## 구현 계획

1. **domain**: `Holiday(LocalDate date, String name)`, `HolidayNames`(API 이름을 보이는 이름으로, D1) (REQ-WEB-38)
2. **domain**: `ClosureCalendar.of(List<Holiday>)` (REQ-WEB-38, REQ-DATA-16)
   - `Optional<String> reasonFor(LocalDate)`: 휴일 이름, 없으면 주말의 요일, 평일이면 빈 값. 연말 휴장일은 이유가 아니다
   - `Optional<LocalDate> nextFilingDate(LocalDate)`: 다음 날부터 주말과 공휴일이 아닌 첫 날. 연말 휴장일은 접수일이다. 휴일 자료가 없는 해로 넘어가면 빈 값(D4)
   - `List<Closure> upcoming(LocalDate, int)`, `List<Closure> inMonth(YearMonth)`: 평일 휴장일. 연말 휴장일은 시장만 쉰다고 표시한다
3. **domain 포트**: `HolidaySource.fetch(Year)`, `HolidayRepository.replaceYear(Year, List<Holiday>)`, `findBetween`
4. **persistence**: `holiday(date, name)` 표. 한 해를 한 트랜잭션에서 통째로 바꿔, 취소되거나 옮겨진 휴일이 남지 않게 한다 (REQ-DB-03)
5. **client**: 받은 행 수와 `totalCount`가 다르거나 0건이면 실패로 올린다. `isHoliday`가 `Y`인 행만 쓴다 (REQ-DATA-16)
6. **app-batch**: `holidayJob`이 올해와 다음 해를 받아 저장한다. 실패하면 기존 값을 두고 관리자에게 알린다 (D2)
7. **web**: `GET /api/closures?date=`. 이유, 다음 접수일, 다가오는 휴장일 5개, 이번 달 달력을 준다. 날짜는 표시 문자열을 함께 준다 (REQ-WEB-24, REQ-WEB-34)
8. **frontend**: 목록이 비었을 때만 부르고 E2 화면을 그린다. 공시가 들어오면 목록으로 바뀐다. 받지 못하면 지금의 안내 한 줄을 보인다 (REQ-WEB-38, REQ-WEB-25, D4)
9. **목업**: `MOCK_CASE=empty`에 휴일, 주말, 평일, 연말을 고르는 값을 더한다 (REQ-WEB-35)

### 달력의 달 이동 (2026-12-24 추가, 사용자가 시안 3안으로 확정)

10. **domain**: `ClosureCalendar.browsableMonths(LocalDate today)`: 올해 1월부터 다음 해 12월까지. 다음 해 자료가 없으면 올해 12월까지 (REQ-WEB-38)
11. **web**: 응답의 `month`를 `months`로 바꾼다. 달마다 표시 문자열, 1일 앞 빈칸 수, 날 수, 휴장일의 날짜와 이름만 담는다. 달을 넘길 때마다 부르지 않아 로딩과 실패 상태가 생기지 않는다 (REQ-WEB-24, REQ-WEB-34)
12. **frontend**: 연도와 월, 이전 달, 다음 달, "오늘" 버튼, 그 달 휴장일 이름. 자정이 지나 새 날의 자료를 받으면 이번 달로 돌아간다. 오늘이 연말 휴장일이면 이유로 나오지 않으므로 달력 아래에 이름을 쓴다 (REQ-WEB-38)

## 결정 필요
> 2026-12-24 사용자가 모두 추천안(A)으로 확정했다
- [x] D1. 휴일 이름 - A. 시안처럼 바꾼다: 1월1일 → 새해 첫날, 기독탄신일 → 성탄절, 대체공휴일(설날) → 설날 대체공휴일, 설날과 추석 사흘은 연휴, 당일, 연휴. 이름이 둘이면 쉼표로 잇고, 그 밖의 이름은 API 그대로 쓴다 / B. 모두 API 이름 그대로. 추천 A: 사흘이 모두 "설날"이면 어느 날이 명절인지 알 수 없다
- [x] D2. 받는 방법 - A. 하루 한 번 배치로 받아 DB에 저장한다 / B. 화면을 열 때 서버가 API를 불러 캐시한다. 추천 A: 포털이 멈춰도 화면이 그대로 나오고, 임시공휴일은 포털에 올라온 다음 날 반영된다
- [x] D3. 연말 휴장일 - A. 그해 마지막 평일(공휴일 제외)로 계산한다 / B. 해마다 손으로 넣는다 / C. 보이지 않는다. 추천 A: 최근 5년이 모두 맞았다. 거래소가 규칙을 바꾸면 틀릴 수 있어 이유로는 쓰지 않는다
- [x] D4. 휴일 정보가 없을 때(배치가 한 번도 성공하지 않음, 올해 자료 없음) - A. 지금의 안내 한 줄만 보인다 / B. 주말과 달력만이라도 보인다. 추천 A: 휴일을 모르면 다음 접수일이 틀릴 수 있다
- [x] D5. 주말과 겹친 공휴일(2026-08-15 토요일 광복절) - A. 그날의 이유로는 휴일 이름을 쓰고, 다가오는 휴장일과 달력 표시에서는 뺀다 / B. 모두 보인다. 추천 A: 원래 쉬는 날이라 목록 다섯 줄을 차지할 이유가 없다. 시안과도 같다

## 검증

> 먼저 테스트 확인: 완료 (2026-12-24)
> 달 이동 먼저 테스트 확인: 완료 (2026-12-24)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-38 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/calendar/HolidayNamesTest.java` | 바꾸는 이름 전부, 설날과 추석 사흘, 이름이 둘인 날, 모르는 이름은 그대로 (D1) |
| REQ-WEB-38 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/calendar/ClosureCalendarTest.java` | 이유: 공휴일, 토요일, 일요일, 평일, 연말 휴장일, 주말과 겹친 공휴일(D5) |
| REQ-WEB-38 | 단위 | 먼저 | 위와 같음 | 다음 접수일: 금요일, 추석 연휴, 연휴 뒤 주말, 연말 휴장일, 해를 넘길 때 |
| REQ-WEB-38 | 단위 | 먼저 | 위와 같음 | 다가오는 휴장일 5개: 오늘은 빼고 내일은 넣음, 해를 넘김, 연말 휴장일이 평일이거나 주말과 공휴일에 걸릴 때(D3) |
| REQ-WEB-38 | 단위 | 먼저 | `backend/src/test/java/bayes/domain/calendar/ClosureCalendarMonthsTest.java` | 넘길 수 있는 달: 두 해 모두 있을 때, 다음 해 자료가 없을 때, 해가 바뀐 날. 달마다의 휴장일 이름: 여러 개, 없음, 주말과 겹친 공휴일, 연말 휴장 |
| REQ-DATA-16 | 계약 | 나중 | `backend/src/test/java/bayes/client/publicdata/PublicDataHolidaySourceContractTest.java` | 녹화한 실제 응답, 행 수 불일치, 0건, 오류 코드 |
| REQ-DATA-16 | 저장소 | 나중 | `backend/src/integrationTest/java/bayes/persistence/HolidayRepositoryIntegrationTest.java` | 한 해를 바꾸면 사라진 휴일이 남지 않고 다른 해는 그대로다 |
| REQ-DATA-16 | 배치 | 나중 | `backend/src/integrationTest/java/bayes/app/batch/holiday/HolidayJobIntegrationTest.java` | 두 번 돌려도 같은 결과, 실패하면 기존 값 유지 |
| REQ-WEB-38, REQ-WEB-24 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/web/ClosureApiIntegrationTest.java` | 휴일, 평일, 자료 없음(D4), 잘못된 날짜 400 |
| REQ-WEB-38 | 단위 | 나중 | `frontend/src/components/no-disclosure-day.test.tsx` | 네 상태의 문구, 휴일 정보를 못 받으면 안내 한 줄, 공시가 들어오면 목록으로 바뀜, 달 이동과 양 끝, "오늘" 버튼, 휴장일이 없는 달 |

## Deviation Log
- 뼈대: `backend/src/main/java/bayes/domain/calendar/{Holiday,Closure,HolidayNames,ClosureCalendar}.java`
- `PublicDataCaller`: 시세 client의 호출부(인증키, 하루 한도, 재시도, 오류 해석)를 꺼내 특일 정보와 함께 쓴다 - 이유: 같은 포털의 오류 코드 해석을 두 벌 두지 않는다. 시세 계약 테스트는 생성 부분만 바꿨고 모두 통과한다
- `ClosureCalendar.covers(int)` 추가 - 이유: 휴일 자료가 있는 해인지 웹이 물어야 한다(D4)
- `GET /api/closures`: 휴일 자료가 없으면 200에 `data`가 null이다. 캐시는 5분 - 이유: 오류가 아니라 아직 모르는 상태다
- 저장: 하루에 이름이 둘일 수 있어 키를 (날짜, 받은 순서)로 두었다. 이름은 받은 그대로 저장하고 읽을 때 바꾼다
- `JobParameterDates`를 public으로 - 이유: 휴일 잡도 같은 날짜 검사를 쓴다
- `frontend/tsconfig.json` `allowImportingTsExtensions` - 이유: 목업 서버는 노드가 바로 실행해 `.ts` 확장자가 필요하다
- 화면: 글자 크기를 토큰에 맞춰 시안보다 1~4px 아래에 온다. 달력은 낭독기가 읽도록 표로 만들었다. 글자 200%에서 휴일 이름을 날짜 아래로 내리고 달력 숫자를 칸에 맞춘다
- 실제 포털과 로컬 DB로 `holidayJob`을 돌려 보지는 않았다. 같은 주소와 파라미터의 실제 응답을 녹화해 계약, 배치 테스트에 썼다
- `HolidaySource.fetch`, `HolidayRepository.replaceYear`는 `Year` 대신 `int`를 받는다
- 리뷰 반영: 휴장일을 받지 못하면 30초 뒤 다시 부른다(자료 없음은 다시 부르지 않는다). `AbortSignal.any`는 iOS 17.3 이하에 없어 쓰지 않는다. 시간 축의 간격을 rem으로 바꿔 글자를 키워도 점이 이름에 붙지 않는다. 휴장일 원의 색(바탕과 1.46:1)은 확정 시안대로 둔다(사용자 결정)
- 뼈대: `ClosureCalendar.browsableMonths`
- 달 이동: 날짜 숫자도 API의 표시 문자열(`dayTexts`)로 받는다(REQ-WEB-34). 끝에서는 초점을 잃지 않게 `disabled` 대신 `aria-disabled`를 쓰고, "오늘"을 누르면 버튼이 사라지므로 초점을 "이전 달"로 옮긴다. 달력은 다섯 줄 높이를 지키고, 여섯 줄인 달에서만 아래 내용이 38px 내려간다(시안과 같음)
- 달 이동 리뷰 반영: 버튼 셋을 한 묶음으로 두고 "오늘" 자리를 늘 비워 글자를 키워도 화살표가 움직이지 않는다. 오늘이 연말 휴장일이면 이름 뒤에 "주식시장만 쉬고 공시는 올라와요"를 붙인다(확정 시안에 없던 상태, 사용자 승인)
