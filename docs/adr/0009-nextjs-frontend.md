# 0009. Next.js 프론트엔드와 Vercel 배포

- 상태: 채택
- 날짜: 2026-12-13
- 관련: OQ-14, OQ-15, REQ-WEB-01, REQ-WEB-03, REQ-WEB-06, REQ-WEB-14, REQ-WEB-16, REQ-WEB-19, REQ-WEB-20, REQ-WEB-23~25, REQ-WEB-27, REQ-WEB-29~34, REQ-DIS-04, REQ-DIS-06~08, REQ-DIS-11, REQ-DIS-15, REQ-DIS-16, ADR-0004, ADR-0008, #62, #64

## 맥락
명세는 웹을 Thymeleaf + htmx + Chart.js 서버 렌더링으로 정했다(REQ-WEB-01). 서버 렌더링을 고른 이유는 세 가지다.

- 검색 노출: 상세 페이지 title과 description(REQ-WEB-19), 매일 만드는 sitemap(REQ-WEB-20)
- 모바일 성능: Lighthouse 모바일 성능 80점 이상(REQ-WEB-27)
- 읽기 전용 화면이라 클라이언트 상태가 거의 없다(REQ-WEB-02)

프론트엔드를 백엔드와 병행해 만들면서, React 학습과 포트폴리오 목적으로 React 기반 프론트엔드를 쓰기로 했다(2026-12-13). 위 세 요구는 그대로 지켜야 한다.

## 결정
- **프레임워크**: Next.js(App Router, TypeScript)를 같은 레포 `frontend/`에 둔다. 백엔드는 `backend/`에 있다(#62) (REQ-WEB-29)
- **렌더링**: 페이지는 서버 컴포넌트가 API를 불러 HTML로 만든다. 재검증 주기는 추적표의 캐시 시간을 따른다(`/` 30초, `/d` 5분, `/stats`와 `/stats/{type}` 1시간, `/c` 10분, `/about/method`, `/terms`, `/disclaimer` 1일). 검색 노출과 모바일 성능 요구를 서버 렌더링으로 지킨다
- **30초 갱신**: `/`는 클라이언트에서 같은 출처 API를 30초마다 다시 불러 새 항목만 더한다 (REQ-WEB-30)
- **백엔드 역할**: Spring은 JSON API(`{ data, meta }`, REQ-WEB-24)만 제공하고 템플릿을 두지 않는다
- **출처**: 브라우저는 Next.js rewrites로 같은 출처의 `/api/*`를 부른다. 백엔드 CORS는 외부 출처를 막은 채로 둔다 (REQ-WEB-25)
- **숫자 표시**: API가 원값과 표시 문자열을 함께 내려준다(`meanCar`, `meanCarText`). 표시 문자열은 백엔드 포맷터 하나가 만들어 텔레그램 메시지와 같은 형식을 쓴다. 프론트는 원값을 차트 좌표에만 쓰고, 보이는 숫자(점 라벨, 툴팁, 표)는 표시 문자열을 그대로 쓴다. 차트에 숫자 축 눈금을 두지 않는다. 자릿수는 OQ-15에서 정한다 (REQ-WEB-34, 절대 규칙 C)
- **기간별 통계**: `/stats/{type}`는 저장된 4개 시점(D0, D+1, D+5, D+20)의 실제 주가 변화 평균, 중앙값을 0%에서 좌우로 뻗는 막대로 보인다. 모든 유형과 시장에 한 눈금을 쓴다. 노출 여부와 ALL 대체는 창마다 정해지므로(REQ-STAT-21, REQ-STAT-24), 네 창이 모두 노출되고 같은 기준일 때만 막대를 그리고 아니면 표만 보인다 (REQ-WEB-41, 절대 규칙 A, C). 처음에는 네 점을 직선으로 잇는 곡선으로 정했으나(REQ-WEB-31) 시안에서 막대로 바꿨다(2027-01-02, #116). 이어진 선은 저장하지 않은 사이 값과 흐름이 있는 것처럼 읽히고, 사용자가 그래프를 이해하기 어렵다고 했다
- **면책**: 프론트는 면책, 고지 문장을 갖지 않고 API가 내려준 값만 쓴다. SHORT는 `meta.disclaimer`(REQ-DIS-08)로 받고, LONG과 통계 고지의 전달 경로는 API 이슈에서 정한다. 값을 받지 못하면 통계 블록을 그리지 않는다 (REQ-DIS-15, 절대 규칙 B)
- **출력**: 외부 문자열은 JSX 텍스트 바인딩으로만 출력하고 `dangerouslySetInnerHTML`을 쓰지 않는다 (REQ-WEB-32)
- **문구 검사**: 화면 코드와 문구 파일은 `frontend/src`에 둔다. `check-compliance.sh`가 그 아래 `ts`, `tsx`, `js`, `jsx`, `md`, `mdx`, `json` 파일을 같은 금지어 목록으로 검사하고, 면책 문장 복사도 줄바꿈과 공백을 무시하고 검사한다. 프론트 코드에 직접 쓰는 문구(제목, 라벨, 안내, 방법론 설명)는 Thymeleaf였다면 `templates/`에 있어 이미 검사 대상이었다 (REQ-DIS-16)
- **배포**: 프론트는 Vercel(Hobby, Root Directory `frontend`)에 둔다. Hobby는 비상업 용도만 허용하는데 ADR-0008의 비상업 운영과 맞는다. 백엔드는 ADR-0004 서버에 그대로 둔다

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| Next.js(App Router) + Vercel | 서버 렌더링으로 검색 노출, 성능 요구를 지킨다. React 학습, 포트폴리오. Vercel이 Next.js 배포를 기본으로 지원 | 백엔드와 배포가 둘로 나뉜다. 백엔드 외부 HTTPS 주소가 필요하다 | 채택 |
| Thymeleaf + htmx + Chart.js (명세 원안) | 배포 하나, 요구사항 그대로 | React를 쓰지 않아 학습, 포트폴리오 목적과 맞지 않는다 | 기각 |
| React SPA (Vite) | 구성이 단순하다 | 클라이언트 렌더링이라 상세 페이지 title, description과 첫 화면 성능을 지키기 어렵다 | 기각 |
| 별도 프론트 레포 | 레포가 나뉘어 각자 단순하다 | 이슈, 계획서, REQ 추적과 하네스가 두 곳으로 나뉜다 | 기각 |
| 프론트도 동아리 서버에 배포 | 배포처가 하나 | 서버 자원 여유가 작고(ADR-0004) Next.js 서버를 직접 운영해야 한다 | 기각 |
| 프론트에서 숫자 형식 지정 | API가 단순하다 | 텔레그램과 웹의 형식이 두 곳에서 따로 정해져 어긋날 수 있다 | 기각 |
| D0～D+20 21개 시점 곡선 (명세 원안) | 곡선이 촘촘하다 | 통계 테이블은 4개 창(`car_0_0`, `car_0_1`, `car_0_5`, `car_0_20`)만 저장한다. 시점을 늘리려면 통계 배치와 스키마를 바꿔야 한다 | 기각 (필요하면 별도 결정) |
| 면책 문장을 빌드 때 TypeScript 상수로 생성 | 출처는 하나로 남는다 | 프론트 빌드가 백엔드 소스에 묶이고 Vercel 빌드에 생성 단계가 필요하다 | 기각 |

## 영향
- REQ 폐기와 대체: WEB-01 → WEB-29, WEB-03 → WEB-30, WEB-06 → WEB-31 → WEB-41, WEB-14 → WEB-32, WEB-23 → WEB-33 → WEB-42
- REQ 신설: WEB-34, DIS-15, DIS-16
- REQ 수정: WEB-20 검증 방법(배치 → 단위. sitemap은 프론트가 하루 주기로 다시 만든다). sitemap에 넣을 공시 목록 API는 API 이슈에서 정한다
- 나머지 WEB, DIS 요구사항은 그대로다. 프론트에서 지키는 방식:
  - WEB-12, WEB-13 경로 변수 검증은 API와 프론트 라우트 양쪽에서 지킨다
  - WEB-17 `Cache-Control`은 API 응답에 둔다. 페이지 캐시는 Next.js 재검증이 맡는다
  - WEB-16(차트 숫자를 표로도), DIS-06(푸터 면책), DIS-07(통계 고지)은 프론트가 API 값으로 그린다
- 규칙: `frontend.md` 신설, `web.md`(JSON API 기준), `compliance.md`(적용 경로에 `frontend/src`)
- 센서: `check-compliance.sh`가 `frontend/src`의 화면 코드와 문구 파일을 검사한다(코드 파일의 줄 전체 주석과 블록 주석, 테스트 파일 제외)
- 목업 데이터: 테스트와 로컬 개발에서만 쓰고, 운영 빌드가 목업을 불러오면 실패시킨다(장치는 뼈대 이슈). 가짜 통계가 공개 화면에 나가지 않게 한다 (절대 규칙 C)
- 리뷰 기준: 프론트 화면 문구도 compliance-reviewer 대상이다. 프론트 코드의 REQ 대비 동작(30초 갱신, 재검증 주기, 경로 변수 404)을 볼 리뷰어 배정은 뼈대 이슈에서 정한다
- 전제 조건: Vercel이 부를 수 있는 백엔드 외부 HTTPS 주소. ADR-0004 전제 조건 표의 "외부 HTTPS"와 같은 항목이고 아직 미확인이다. 그 전에는 목업 데이터나 로컬 백엔드로 개발한다
- 함수 리전은 서울(`icn1`)이다. Hobby 플랜에서 고를 수 있는 것을 첫 미리보기 배포에서 확인했다 (#106, 2027-01-01)
- 개발 도구(구조 결정은 아니다, 뼈대 이슈에서 설치): impeccable(디자인 스킬은 하나만), Vercel react-best-practices, composition-patterns, web-design-guidelines, typescript-lsp, next-devtools-mcp, chrome-devtools-mcp, 내장 dataviz. 다듬기 단계에서 fix-layout-shift. 디자인 스킬이 화면 문구를 지어내지 않게 `frontend.md`가 막는다
