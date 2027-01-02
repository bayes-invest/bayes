# [PLAN-116] 통계 화면

> 이슈: #116 / 브랜치: feat/116-stats-page
> 먼저 머지할 것: PR #118 (이 브랜치는 그 위에 쌓았다)
> 요구사항: REQ-WEB-05, REQ-WEB-16, REQ-WEB-17, REQ-WEB-34, REQ-WEB-41, REQ-WEB-42, REQ-STAT-21, REQ-STAT-24, REQ-DATA-15, REQ-DIS-07, REQ-DIS-15

## 목표
`/stats`에서 공시 유형마다 과거 공시 뒤의 평균과 중앙값을 견주고, 유형을 고르면 네 기간의 변화를 막대로 본다. 모양의 기준은 `docs/design/mockups/stats.html`과 `docs/DESIGN.md`다.

## 지금 상태에서 확인한 것
- 실제 집계(`research/stats/RESULT.md`)에서 30건 이상인 키는 세부 유형 68개, 유형 전체 84개다. 일반공모 유상증자의 코스피만 네 기간이 모두 모자라고, 전체 시장에서 한 기간만 모자란 유형은 없다. 공모 전환사채는 3건이라 보일 수 없다
- 그래서 "기간마다 기준이 달라 표로만" 보이는 경우는 지금 자료에는 없고, 표본이 30건 근처인 유형에서 생길 수 있다
- `TypeStatLookup`은 시장이 null이면 `allMarketBasis`가 true다. 사용자가 "전체"를 고른 것은 대체가 아니므로 이 화면에서는 false로 바꿔야 한다
- 유형 10개 x 시장 3개 x 기간 4개는 120칸이라 한 번에 내려 줄 수 있다

## 영향 범위
- 신규: `backend/src/main/java/bayes/module/web/` - `StatApiController`, `service/StatListChooser`, `dto/TypeStats`, `dto/MarketStats`, `dto/StatListView`
- 신규: `frontend/src/app/stats/`(목록, `[type]`, 불러오기 실패), `frontend/src/components/stat-board.tsx`, `period-bars.tsx`, `frontend/src/lib/stat-list.ts`, `bar-scale.ts`, 목업
- 수정: `site-header.tsx`(메뉴), `stat-section.tsx`(기간 탭과 출처를 따로 떼어 함께 쓴다)

## 구현 계획
> 의존 방향 순서.

1. **module/web**
   - `StatListChooser.choose()`: 유형, 시장, 기간마다 보일 통계를 고른다. `List<TypeStats>`, `TypeStats(type, subType, markets)`, `MarketStats(market, windows)`, 기간은 `WindowStat`을 그대로 쓴다 (REQ-WEB-05, REQ-STAT-21, REQ-STAT-24, D2)
   - `StatListView`: 유형 이름(`DetailTypeName`), 표시 문자열(`StatNumberFormat`), 표본 기간, 통계 고지 (REQ-WEB-34, REQ-DIS-07)
   - `GET /api/stats`: 캐시 1시간 (REQ-WEB-42, REQ-WEB-17, D1)
2. **frontend/lib**
   - `barScale(values: number[]): BarScale`, `barOf(value: number, scale: BarScale): { start: number; length: number }`: 0%를 포함한 한 눈금과, 눈금 전체를 1로 본 막대의 자리와 길이 (REQ-WEB-41)
   - `stat-list.ts`: API 타입, 유형 화면 주소 `statHref`
3. **frontend/components**
   - `PeriodBars({ windows, scale, win, onSelect })`: 네 기간의 막대나 표 (REQ-WEB-41, REQ-WEB-16)
   - `StatBoard({ types, notice })`: 시장과 기간 고르기, 유형 표, PC의 오른쪽 판 (REQ-WEB-05, REQ-DIS-15)
4. **화면**: 서버 컴포넌트가 API를 1시간마다 다시 읽는다. 유형 화면의 주소는 `/stats/RIGHTS_ISSUE?sub=THIRD_PARTY&market=KOSPI&win=5`다. 고른 시장과 기간은 기본값(전체, 5일 뒤)이 아닐 때만 주소에 적어, 휴대폰에서 유형을 오가도 이어진다
5. **메뉴**: 모든 화면의 로고 줄에 "오늘의 공시", "통계"를 둔다
6. **확인**: 확정 시안과 320, 360, 390, 1000, 1280px에서 나란히 비교한다. 글자 200%, 키보드, 화면 낭독기 이름, 동작 줄이기도 본다

범위 밖: `/about/method`(REQ-WEB-08), `/disclaimer`, 텔레그램

## 결정 필요
> 2027-01-02 사용자 결정: D1~D5 모두 추천안(A)

- [x] D1. 통계 API - A. `GET /api/stats` 하나가 모든 유형, 시장, 기간을 주고 두 화면이 함께 쓴다(REQ-WEB-42를 새로 두고 REQ-WEB-33은 폐기) / B. 목록 API와 유형별 API(REQ-WEB-33)를 따로 둔다. 추천 A: 모든 유형이 같은 눈금을 쓰려면 유형 화면도 전체 값이 필요하고, PC에서 유형을 바꿀 때 기다리지 않는다
- [x] D2. 전체 시장에서 한 기간만 30건 미만인 유형 - A. 목록에 넣지 않는다 / B. 목록에 두고 모자란 기간의 칸에 이유를 적는다. 추천 A: 지금 자료에는 그런 유형이 없고, B는 시안에 없는 칸 모양과 문구가 필요하다. REQ-WEB-05의 "네 기간이 모두"를 "한 기간이라도"로 고친다
- [x] D3. 없는 유형이나 보일 수 없는 유형의 주소 - A. `/stats`로 보낸다 / B. 404 화면을 새로 만든다. 추천 A: 표본이 줄면 어제 있던 유형이 빠질 수 있고, 새 문구가 필요 없다
- [x] D4. 통계를 불러오지 못했거나 면책, 통계 고지가 비었을 때 - A. 목록의 불러오기 실패와 같은 모양에 이미 확정한 문구 "과거 통계를 불러오지 못했어요 / 잠시 뒤 다시 확인해 주세요."를 쓴다. 보일 유형이 하나도 없으면 "과거 통계가 없어요"만 쓴다 / B. 새 문구를 정한다. 추천 A
- [x] D5. 유형 화면의 브라우저 탭 이름 - A. "{유형} 통계 - Bayes" / B. 모두 "통계 - Bayes". 추천 A: 탭을 여러 개 열었을 때 구분된다

## 검증

> 먼저 테스트 확인: 완료 (2027-01-02)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-05, REQ-STAT-21, REQ-STAT-24 | 단위 | 먼저 | `backend/src/test/java/bayes/module/web/service/StatListChooserTest.java` | 유형 10개의 차례, 시장과 기간의 차례, 전체 시장 29건과 30건, 시장별 29건과 30건, 전체를 고르면 대체로 표시하지 않음 |
| REQ-WEB-41 | 단위 | 먼저 | `frontend/src/lib/bar-scale.test.ts` | 0%를 언제나 포함, 내림은 왼쪽, 오름은 오른쪽, 같은 크기면 같은 길이, 0은 길이 0 |
| REQ-WEB-41, REQ-WEB-16, REQ-WEB-34 | 단위 | 먼저 | `frontend/src/components/period-bars.test.tsx` | 네 기간의 숫자, 모두 같은 기준이면 막대, 섞이면 표만, 대체 표시, 고른 기간의 건수 |
| REQ-WEB-05, REQ-DIS-07, REQ-DIS-15 | 단위 | 먼저 | `frontend/src/components/stat-board.test.tsx` | 처음은 전체와 5일 뒤, 시장과 기간 바꾸기, 대체 표시, 유형 화면 주소, PC에서 오른쪽만 바뀜, 고지가 없으면 그리지 않음 |
| REQ-WEB-42, REQ-WEB-17, REQ-WEB-34 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/web/StatApiIntegrationTest.java` | 표시 문자열, 고지, 캐시 1시간, 통계가 없을 때 빈 목록 |
| REQ-WEB-05 | 단위 | 나중 | `backend/src/test/java/bayes/module/web/dto/StatListViewTest.java` | 표본 기간은 가장 이른 날과 가장 늦은 날, 유형 이름 |
| REQ-WEB-05, REQ-WEB-41 | 단위 | 나중 | `frontend/src/app/stats/`의 `page.test.tsx` | 불러오기 실패, 없는 유형, 메뉴의 현재 위치, 계산 방법과 한계, 출처 |

## Deviation Log
- 뼈대: `backend/src/main/java/bayes/module/web/service/StatListChooser.java`(결과는 `dto/TypeStats`, `dto/MarketStats`), `frontend/src/lib/stat-list.ts`, `frontend/src/lib/bar-scale.ts`, `frontend/src/components/period-bars.tsx`, `frontend/src/components/stat-board.tsx`
- `backend/src/main/java/bayes/module/web/service/StatQueryService.java`: 계획에 없던 조회 서비스를 둠 - 이유: 다른 web API처럼 컨트롤러가 `service`의 조회 서비스 하나만 부르게 맞춤
- `frontend/src/components/`의 `period-tabs.tsx`, `price-source.tsx`, `signed-text.tsx`, `type-help.tsx`, `failure-notice.tsx`: 상세와 목록 화면에서 떼어 함께 씀 - 이유: 같은 모양과 문구를 두 벌 두지 않음
- `docs/design/mockups/stats.html`, `docs/DESIGN.md`, `frontend/src/components/`의 `period-bars.tsx`, `period-bars.module.css`, `market-tabs.tsx`, `period-tabs.tsx`: 확정 뒤 사용자가 시안을 다시 정함(2027-01-03) - 이유: 탭을 누를 때 시안에 없던 직사각형이 보였고, 막대가 움직임 없이 바뀌었고, 오른쪽 줄은 막대와 숫자 자리가 눌리지 않았다. 흰 바탕과 막대는 기기의 동작 줄이기 설정과 상관없이 움직인다. 기간 탭은 상세 화면도 함께 바뀐다
- `frontend/src/components/stat-board.tsx`: 기간 탭의 칸 너비가 시안(똑같이 나눔)과 달리 글자 길이를 따름 - 이유: 상세 화면의 탭을 그대로 쓰고, 글자를 200%로 키워도 넘치지 않는다
- `frontend/src/components/site-footer.tsx`: 시안의 "면책 안내" 링크를 두지 않음 - 이유: `/disclaimer` 화면이 아직 없다
- `frontend/src/lib/stat-list.test.ts`: 나중 테스트 하나를 더함 - 이유: 주소에서 시장과 기간을 읽고 적는 규칙(당일 0 포함)을 지킨다
- `frontend/src/lib/use-stat-choice.test.tsx`, `backend/src/test/java/bayes/domain/stats/TypeStatLookupTest.java`: 나중 테스트를 더함 - 이유: 메뉴로 주소만 바뀌었을 때와 통계를 한 번씩만 읽는 것을 지킨다 (리뷰)
- `backend/src/main/java/bayes/domain/stats/TypeStatLookup.java`: 여러 창을 한 번에 고르는 `findAll`을 둠 - 이유: 목록 API가 같은 통계를 기간마다 다시 읽었다. 고르는 규칙은 같다 (리뷰)
