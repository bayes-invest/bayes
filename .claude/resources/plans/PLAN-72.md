# [PLAN-72] 오늘의 공시 목록 화면과 웹 공통 틀

> 이슈: #72 / 브랜치: feat/72-disclosure-list-page
> 요구사항: REQ-WEB-30, REQ-WEB-21, REQ-WEB-24, REQ-WEB-29, REQ-WEB-02, REQ-WEB-15, REQ-WEB-17, REQ-WEB-25, REQ-WEB-32, REQ-WEB-35, REQ-WEB-36, REQ-WEB-37, REQ-DIS-06, REQ-DIS-08, REQ-DIS-15, REQ-BASE-27~32

## 목표
웹의 첫 화면으로 오늘의 중요 공시 목록(`/`)을 만들고, 뒤 화면이 함께 쓸 상단 띠, 면책 푸터, API 공통 응답과 오류 형식을 세운다. 통계 숫자는 다루지 않는다.

## 지금 상태에서 확인한 것
- 백엔드에 웹 서버 의존성이 없다. `module/web`은 비어 있고 app-server는 HTTP를 열지 않는다
- 중요 공시는 하루 중앙값 36건, 95% 68건, 최대 101건이다(로컬 DB, 2025-12-01 이후). 페이지를 나누지 않고 한 번에 준다
- `rcept_dt` 조건을 받치는 인덱스가 없어 하루 조회가 43만 행을 훑는다(약 44ms)
- 정정 공시가 많다. 2025-12-01 이후 중요 공시 9,361건 중 5,013건(54%)이다 → D1
- DART 목록에는 공시 시각이 없다. 우리가 아는 시각은 수집 시각(`first_seen_at`)뿐이다 → D3
- 유형 이름은 `disclosure_type.label_ko`에 있다. 견본의 "자기주식취득", "단일판매ㆍ공급계약" 대신 이 값을 쓴다

## 영향 범위
- 신규: `backend/src/main/java/bayes/module/web/` - 컨트롤러, `DisclosureQueryService`, View, 공통 응답, 오류 처리기
- 신규: `backend/src/main/java/bayes/domain/disclosure/port/DisclosureListQuery.java`, `backend/src/main/java/bayes/domain/disclosure/DisclosureListItem.java` - 목록 조회 포트와 결과
- 신규: `backend/src/main/resources/db/migration/V5_1__disclosure_list_index.sql` - 접수일 인덱스
- 수정: `backend/build.gradle` - `spring-boot-starter-webmvc`
- 수정: `ServerApplication`(웹 모듈 스캔), `BatchApplication`, `SenderApplication`(웹 서버를 띄우지 않게 고정), `JdbcDisclosureRepository`, `application.yml`(오류 응답 설정)
- 신규: `frontend/src/app/page.tsx`(빈 페이지 대체), `frontend/src/components/`(상단 띠, 푸터, 목록), `frontend/src/lib/`(API 호출, 목록 합치기), `frontend/src/mocks/`(목업 API 서버)
- 수정: `frontend/config/backend-url.ts`의 주소 해석을 `frontend/src/lib/`로 옮긴다. 화면 코드는 `src` 밖을 import할 수 없고 서버 컴포넌트도 같은 주소가 필요하다
- 수정: `DESIGN.md` 확정 문구, `frontend.md` 폴더 구조, `requirements.md`

## 구현 계획
> 의존 방향 순서.

1. **domain**: `DisclosureListItem(rceptNo, corpName, corpCls, typeLabel, correction, firstSeenAt)`, 포트 `DisclosureListQuery.findByDate(LocalDate date, boolean importantOnly)` (REQ-WEB-21)
2. **persistence**: 위 포트의 JDBC 구현. 정렬은 수집 시각의 분 내림차순(없는 값은 뒤), 같은 분이면 DART가 준 최신순. 새 공시가 항상 맨 위에 붙는다. V5_1 인덱스 (REQ-WEB-30)
3. **module/web**
   - `ApiResponse<T>(T data, Meta meta)`, `Meta(asOf, disclaimer)`. 만들 때 `Disclaimer.SHORT`가 자동으로 들어간다 (REQ-WEB-24, REQ-DIS-08)
   - `ApiErrorStatus.of(ErrorCode)`: ErrorCode → HTTP 상태의 유일한 자리. 오류 응답은 `ProblemDetail` + `code`, 스택트레이스 없음 (REQ-BASE-27~32)
   - `DisclosureListItemView.from(DisclosureListItem)`: 시장 이름(Y 코스피, K 코스닥, 그 밖은 비움), 시각 문자열(KST `HH:mm`). 엔티티를 넘기지 않는다 (REQ-WEB-15)
   - `GET /api/disclosures?date=&important=`: `data: { date, items }`. `date`를 빼면 오늘(KST), `important=true`면 중요 공시만. `Cache-Control: public, max-age=30` (REQ-WEB-17, REQ-WEB-21). CORS 허용 헤더를 내지 않는다 (REQ-WEB-25)
4. **app**: app-server만 HTTP를 연다. app-batch와 app-sender는 웹 서버 없이 뜬다
5. **frontend 공통**: 와인색 상단 띠(로고, 메뉴), 푸터(API의 `meta.disclaimer`를 그대로 표시, 값이 없으면 문장을 지어내지 않는다) (REQ-DIS-06, REQ-DIS-15)
6. **frontend 목록**
   - 서버 컴포넌트가 API를 30초 캐시로 불러 그린다. 빌드 때 백엔드를 부르지 않게 요청 시점에 렌더링한다 (REQ-WEB-29)
   - `mergeDisclosures(current, next)`: 접수번호로 중복을 빼고 새 공시만 위에 더한다. 응답 날짜가 바뀌면(자정) 목록을 새 날짜로 바꾼다
   - 30초마다 같은 출처 `/api/disclosures`를 부른다. 탭이 가려져 있으면 쉬고, 실패하면 보이던 목록을 유지한다 (REQ-WEB-30)
7. **목업**: `frontend/src/mocks/`의 API 서버를 `npm run mock`으로 띄운다. 회사와 공시는 지어낸 이름, 면책은 자리 표시 문자열 (REQ-WEB-35, REQ-DIS-15)
8. **확인**: 휴대폰(320px, 390px)과 PC 너비 화면을 캡처해 PR을 열기 전에 보여준다

범위 밖: `/d`, `/stats`, `/disclaimer` 화면, Vercel 배포, Lighthouse 측정(REQ-WEB-27)

## 확정 시안 반영 (2026-12-24)

확정 시안 `docs/design/mockups/disclosure-list.html`(H5)로 화면을 다시 만든다. 위 "구현 계획" 5, 6의 모양과 D5, D8의 문구는 이 절이 대신한다. 데이터 흐름(30초 갱신, 합치기, 캐시)은 그대로 쓴다.

1. **frontend/lib** (순수 로직)
   - `groupBySeenAt(items): { seenAtText, items }[]`: 이웃한 같은 시각을 한 묶음으로 (REQ-WEB-30)
   - `countByType(items): { typeLabel, count }[]`: 건수 많은 순, 같으면 목록에 먼저 나온 순 (REQ-WEB-36)
   - `dayColumns(items): { startText, endText, items }[]`: 30분 칸, 08~19시. 밖의 공시가 있으면 한 시간 단위로 늘린다. 30분 정각은 뒤 칸에 넣는다 (REQ-WEB-37, D10)
2. **frontend/components**: 하루 그래프, 유형 탭, 시간 축 목록. `DisclosureFeed`가 목록과 고른 유형을 쥐고 셋에 내려준다. 유형 탭의 순서는 처음 열 때 정하고 새 공시로 바꾸지 않는다(누르려는 순간 자리가 바뀌지 않게). 새 유형은 끝에 붙인다. 날짜가 바뀌면 "전체"로 돌아간다 (REQ-WEB-36, 37)
3. **새 공시**: 0.24초 열림과 1.6초 바탕. 아래를 읽는 중이면 움직임 없이 넣고 읽던 줄을 제자리에 둔다. "동작 줄이기"에서는 열림을 뺀다 (REQ-WEB-30)
4. **공통 틀**: 상단과 바닥글을 새 토큰으로 바꾼다. 옛 토큰 클래스(`bg-card`, `text-2xl` 등)를 모두 없앤다
5. **목업**: 하루에 걸친 36건과 101건인 날(`MOCK_CASE=busy`)을 더한다 (REQ-WEB-35)
6. **확인**: 320, 390, 1280px에서 확정 시안과 나란히 비교한다. 글자 200%, 키보드, 동작 줄이기도 본다

## 결정 필요
> 2026-12-23 사용자 결정: D1~D8 모두 추천안(A). 2026-12-24 사용자 결정: D9~D11 모두 추천안(A). 공시가 없는 날의 이유와 휴장일 안내는 #81로 나누고, 여기서는 안내 한 줄만 보인다

- [x] D1. 정정 공시 - A. 목록에 넣고 "정정" 배지를 단다 / B. 뺀다(채널 발송 기준 REQ-SND-01과 같게). 추천 A: 웹은 그날 올라온 공시를 빠짐없이 보는 곳이고 배지 디자인도 이미 있다. 대신 목록의 절반쯤이 정정이다
- [x] D2. 오늘 중요 공시가 없을 때(주말, 이른 아침) - A. 없다는 안내만 보인다 / B. 가장 최근 날의 목록을 그 날짜와 함께 보인다. 추천 A: 제목이 "오늘의 중요 공시"라 지난 공시를 오늘 것으로 오해하지 않는다. B는 날짜별 보기를 만들 때 함께 정한다
- [x] D3. 목록의 시각 - A. 수집 시각을 보인다 / B. 시각을 빼고 최신순만 지킨다. 추천 A: 공시가 올라온 시각과 폴링 간격(평일 07~20시 1분, 그 밖의 평일 10분, 주말 30분)만큼 차이 날 수 있다. 다만 서버가 멈췄다 켜지면 밀린 공시가 모두 같은 시각으로 보인다. 수집 시각이라는 설명은 방법론 화면(REQ-WEB-08)에 적는다
- [x] D4. 아직 없는 화면으로 가는 링크 - A. 목록 항목은 상세 화면이 생길 때까지 DART 원문을 새 탭으로 열고, "통계" 메뉴와 면책 링크는 그 화면이 생길 때 넣는다 / B. 모두 연결해 두고 그때까지 404. 추천 A: 이 이슈만으로도 쓸 수 있는 화면이 된다. REQ-DIS-06은 면책 링크가 빠지므로 `TODO`로 남긴다
- [x] D5. PC 배치 - A. 휴대폰과 같은 한 줄 목록을 가운데에(최대 너비 640px) / B. 두 열 카드. 추천 A: 최신순을 위에서 아래로 읽는 흐름이 유지된다
- [x] D6. `date` 형식이 틀린 요청 - A. 400 / B. REQ-BASE-32대로 500. 추천 A: 보낸 쪽 잘못이고 서버 장애와 구분된다. 추적표에 쿼리 값 오류 기준이 없어 REQ-BASE-30에 추가한다
- [x] D7. 서버 안 캐시(Caffeine, REQ-WEB-18) - A. 이 API에는 두지 않고 통계 API에서 도입한다 / B. 지금 30초로 넣는다. 추천 A: 인덱스를 넣으면 조회가 가볍고, 30초 캐시를 한 겹 더 쌓으면 새 공시가 그만큼 늦게 보인다
- [x] D8. 새 화면 문구 - A. 아래 표대로 / B. 사용자가 고친 문구. 추천 A (`DESIGN.md`: 확정하지 않은 문구는 사용자에게 확인받는다)

| 자리 | 문구 |
|---|---|
| 페이지 제목 | 오늘의 중요 공시 |
| 제목 아래 날짜 | 2026년 12월 23일 |
| 정정 배지 | 정정 |
| 시장 | 코스피, 코스닥 |
| 공시가 없을 때 | 오늘 올라온 중요 공시가 아직 없습니다 |
| 불러오지 못했을 때 | 공시 목록을 불러오지 못했습니다. 잠시 뒤 다시 확인해 주세요 |
| 브라우저 탭 | 오늘의 중요 공시 - Bayes |

- [x] D9. 탭과 그래프에 보이는 건수 - A. 화면이 지금 보이는 목록의 공시를 센다. REQ-WEB-34에 "목록에 보이는 공시의 건수는 예외"를 적는다 / B. API가 유형별, 30분 칸별 건수 문자열을 내려준다. 추천 A: 새 공시를 더한 목록과 건수가 어긋나지 않는다. 금액이나 통계 값이 아니라 보이는 줄의 수다
- [x] D10. 08~19시 밖에 수집된 공시 - A. 그날 그런 공시가 있을 때만 축을 앞뒤로 늘린다 / B. 양 끝 칸에 넣는다(확정 시안의 임시 동작) / C. 그래프에서 뺀다. 추천 A: B는 07:10 공시를 "08:00 - 08:30"으로, C는 그래프와 "전체" 건수를 어긋나게 보인다. 수집 시각이 없는 공시는 어느 쪽이든 목록에만 보인다
- [x] D11. 목록 인덱스 마이그레이션 번호 - A. `V5_1`로 바꾼다 / B. `V6`로 두고 REQ-DB-03의 뒤 번호를 한 칸씩 민다. 추천 A: REQ-DB-03이 V6을 분류 뷰로 정해 두었고 `V2_1` 선례가 있다. 로컬 DB에는 아직 적용되지 않았다

## 검증

> 먼저 테스트 확인: 완료 (2026-12-24, 확정 시안 반영분. 앞서 쓴 테스트는 2026-12-23)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-24, REQ-DIS-08 | 단위 | 먼저 | `backend/src/test/java/bayes/module/web/dto/ApiResponseTest.java` | 고정 시계의 시각이 `asOf`, `Disclaimer.SHORT`가 `disclaimer`에 들어간다 |
| REQ-BASE-30~32 | 단위 | 먼저 | `backend/src/test/java/bayes/module/web/ApiErrorStatusTest.java` | 공시 없음, 종목 없음은 404, 외부 오류 4종은 503, 나머지는 500(안쪽에서 난 `INVALID_INPUT` 포함). 전체 ErrorCode를 돈다. 쿼리 값 오류 400(D6)은 통합에서 본다 |
| REQ-WEB-15, REQ-WEB-21 | 단위 | 먼저 | `backend/src/test/java/bayes/module/web/dto/DisclosureListItemViewTest.java` | Y, K, E, 빈 값의 시장 이름. UTC 15:00 앞뒤가 KST 날짜 경계에서 `23:59`, `00:00`. 수집 시각이 없으면 빈 값 |
| REQ-WEB-30 | 단위 | 먼저 | `frontend/src/lib/merge-disclosures.test.ts` | 새 공시만 위에 추가, 중복 없음, 순서 유지, 새 공시가 없으면 그대로, 날짜가 바뀌면 교체, 늦게 도착한 어제 응답은 무시 |
| REQ-WEB-11 | 단위 | 먼저 | `frontend/src/lib/dart-url.test.ts` | 접수번호로 DART 원문 주소를 만든다 (D4) |
| REQ-WEB-30 | 단위 | 먼저 | `frontend/src/lib/group-by-seen-at.test.ts` | 같은 시각은 한 묶음, 다른 시각은 나뉨, 순서 유지, 시각이 없는 공시, 빈 목록 |
| REQ-WEB-36 | 단위 | 먼저 | `frontend/src/lib/count-by-type.test.ts` | 유형별 건수와 순서, 같은 건수의 순서, 정정도 같은 유형으로 셈, 유형이 없는 공시, 빈 목록 |
| REQ-WEB-37 | 단위 | 먼저 | `frontend/src/lib/day-columns.test.ts` | `08:29`와 `08:30`, `08:00`과 `07:59`, `18:59`와 `19:00`(D10), `23:59`, 시각이 없는 공시, 빈 목록, 칸의 시작과 끝 글자 |
| REQ-WEB-36, REQ-WEB-37 | 단위 | 나중 | `frontend/src/components/*.test.tsx` | 유형을 고르면 목록과 진한 점이 바뀜, 새 공시로 건수가 바뀜, 탭 순서 유지, 날짜가 바뀌면 "전체", 칸을 누르면 시간대와 건수 |
| REQ-WEB-30 | 저장소 | 나중 | `backend/src/integrationTest/java/bayes/persistence/DisclosureListQueryIntegrationTest.java` | 날짜 경계, 중요 여부 거르기, 정정 포함(D1), 정렬, 분류 전 공시 |
| REQ-WEB-02, 17, 21, 25, REQ-BASE-27, 28 | 통합 | 나중 | `backend/src/integrationTest/java/bayes/module/web/DisclosureApiIntegrationTest.java` | 응답 모양, 기본 날짜, 캐시 헤더, 다른 출처 요청에 허용 헤더 없음, 틀린 날짜, 없는 경로 404, 스택트레이스 없음, 쓰기 메서드 매핑 없음 |
| REQ-BASE-07 | 통합 | 나중 | 기존 `BatchApplicationIntegrationTest` | 배치 앱이 웹 서버를 띄우지 않는다 |
| REQ-WEB-30, REQ-DIS-15 | 단위 | 나중 | `frontend/src/app/page.test.tsx`, `frontend/src/components/*.test.tsx` | 목록, 빈 날, 실패 화면. 30초 뒤 추가, 가려진 탭에서 쉼, 실패해도 목록 유지. 푸터는 API 값만 표시하고 없으면 비움 |
| REQ-WEB-29, REQ-WEB-35 | 수동 | 나중 | - | 목업 서버와 실제 로컬 백엔드로 각각 띄워 화면 캡처, 운영 빌드 통과 |

## Deviation Log
- 뼈대: `backend/src/main/java/bayes/domain/disclosure/DisclosureListItem.java`
- 뼈대: `backend/src/main/java/bayes/module/web/ApiErrorStatus.java`
- 뼈대: `backend/src/main/java/bayes/module/web/dto/ApiResponse.java`, `DisclosureListItemView.java`
- 뼈대: `frontend/src/lib/disclosures.ts`, `merge-disclosures.ts`, `dart-url.ts`
- 검증 표: REQ-WEB-11 먼저 테스트 추가 - 이유: D4로 목록이 DART 원문을 연다
- `DisclosureListView`: 응답에 `dateText` 추가 - 이유: 보이는 날짜 문자열도 백엔드가 만든다 (REQ-WEB-34)
- `mergeDisclosures`: 제네릭으로 변경 - 이유: `dateText`를 함께 넘긴다. 먼저 쓴 테스트는 그대로다
- `frontend/src/lib/today-disclosures.ts`: 서버가 오늘 날짜를 주소에 넣어 부른다 - 이유: Next 캐시는 만료된 값을 한 번 더 내줄 수 있어 어제 목록이 오늘 것으로 나갈 수 있다 (D2)
- `frontend/src/lib/use-refresh.ts`: 화면이 열린 직후에도 한 번 부른다 - 이유: 위와 같은 묵은 응답을 바로 메운다
- `frontend/src/components/load-failure.tsx`: 불러오지 못한 화면도 30초마다 스스로 다시 시도한다 - 이유: 복구되면 목록과 면책이 함께 나온다
- `frontend/config/backend-url.ts`: 주소 해석은 `src/lib/backend-url.ts`, rewrites는 `config/api-rewrites.ts`로 나눔
- `ApiExceptionHandler`: Spring이 만든 4xx의 `code`는 `COM-001` - 이유: 맞는 ErrorCode가 따로 없다. 요청 값이 담긴 설명은 빼고 상태와 코드만 준다
- `DisclosureApiController`: 연도가 1~9999를 벗어난 날짜는 400 - 이유: ISO 형식은 받지만 DB의 date 범위를 넘어 500이 된다
- 검증 표: `BatchApplicationIntegrationTest` 대신 `backend/src/integrationTest/java/bayes/app/NonWebApplicationIntegrationTest.java` - 이유: `@SpringBootTest`는 main을 거치지 않아 웹을 끈 설정을 볼 수 없다. `ApiErrorIntegrationTest`도 추가
- REQ-BASE-25, 26, 30은 `TODO`로 둔다 - 이유: 경로 변수를 받는 API가 아직 없다
- 화면 재검토(2026-12-23, 사용자 요청): 목록을 카드에서 구분선 줄로 바꾸고 회사명을 한 줄로 고정 - 이유: 카드, 배지, 꺾쇠가 줄마다 되풀이돼 흔한 화면처럼 보이고 긴 회사명이 두 줄이 됐다
- D1: 정정 배지를 유형 앞 `[정정]` 글자로 바꿈. 정정 공시를 목록에 넣는 결정은 그대로다
- D8: 제목 "주요 공시", 탭 "주요 공시 - Bayes", 빈 날 "오늘 올라온 주요 공시가 아직 없습니다"로 바꿈 - 이유: 날짜가 바로 아래 있다
- `SiteHeader`: 메뉴를 뺌 - 이유: 갈 수 있는 화면이 하나뿐이다. 통계 화면이 생길 때 넣는다
- 확인: 실제 공시를 옮긴 임시 DB와 운영 빌드로 320, 390, 1280px 화면과 30초 추가를 확인했다. 하루 조회는 V6 인덱스로 약 1ms
- 확정 시안(2026-12-24): 목록을 흰 판과 시간 축, 유형 탭, 하루 그래프로 바꿈 - 이유: 구분선 목록이 글자만 띄운 것처럼 보인다는 사용자 의견. REQ-WEB-36, 37 추가
- 뼈대: `frontend/src/lib/group-by-seen-at.ts`, `count-by-type.ts`, `day-columns.ts`
- `frontend/src/lib/feed-state.ts` 추가 - 이유: 목록, 고른 유형, 탭 순서, 새로 들어온 공시가 함께 바뀌어 한 상태로 묶었다
- 유형을 목록 중간에서 바꾸면 고른 유형의 첫 공시로 올린다 - 이유: 목록이 짧아져 중간부터 보인다. 확정 시안에는 없던 동작이다
- PC의 시각은 18px 대신 `text-label`(16px), 그래프 설명은 `text-note`의 줄 높이를 쓴다 - 이유: `DESIGN.md`의 글자 기준. 목록이 시안보다 2~3px 아래에서 시작한다
- 하루 그래프: 축이 16시간보다 길면 시각을 6시간마다 쓴다 - 이유: 좁은 화면에서 글자가 겹친다 (D10)
- `page.test.tsx`, `disclosure-feed.test.tsx`(나중 테스트): 확정 문구와 시각 배치에 맞게 기대값을 바꿨다
- 확인: 운영 빌드와 목업으로 320, 360, 390, 768, 1280, 1600px의 줄 위치를 시안과 비교했다. 자리 열림, 읽던 자리(0.3px 안), 탭 고정, 많은 날, 빈 날, 실패, 글자 200%를 확인했다
- `DisclosureSql` 정렬: 수집 시각순에서 분 단위로 바꾸고 같은 분은 먼저 수집한 것부터 - 이유: DART가 최신부터 주는데 받은 순서대로 시각을 찍어 한 회차 안에서 최신순이 뒤집혔다(실제 기록의 이웃한 19쌍 중 13쌍). 접수번호는 계열이 섞여 순서로 쓸 수 없다. 회차가 분을 넘기면 그 사이의 역전은 남는다
- `mergeDisclosures`: 새 공시를 무조건 위에 붙이지 않고 서버 순서를 따른다 - 이유: 늦게 분류된 공시가 시각과 다른 자리에 붙었다. 먼저 쓴 테스트는 그대로 통과한다
- `catchUp`: 화면을 연 뒤 첫 응답은 움직임 없이 합치고 탭 순서를 다시 정한다 - 이유: 서버가 그린 목록이 오래된 캐시일 수 있다
- 하루 그래프: 한 칸에 몰리면 점을 4px보다 작게 줄인다. 말풍선 너비는 화면 밖으로 나가지 않게 152px로 고정한다(시안은 내용에 맞춘 약 138px)
- 리뷰 반영: 글자 200%에서 시장을 다음 줄로 내리고 그래프 시각을 하나 걸러 쓴다. 고정 탭에 초점 줄이 가리지 않게 했다. 날짜가 바뀌면 맨 위로 올린다
