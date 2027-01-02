---
description: 프론트엔드(Next.js) 작성 규칙. 화면 문구, 숫자, 면책, 출력, 차트, 라우트
paths:
  - "frontend/**"
---

# Frontend

ADR-0009. 프론트 코드의 REQ 대비 동작은 frontend-reviewer, 화면 문구는 compliance-reviewer, 화면의 모양은 design-reviewer가 본다.

## 구조와 도구
- 화면 코드와 문구 파일은 `frontend/src` 아래에 둔다. 문구 센서가 이 범위만 본다 (REQ-DIS-16)
- `src/app/` 라우트, `src/components/` 화면 조각, `src/lib/` API 호출과 순수 로직, `src/mocks/` 목업 API 서버(`npm run mock`, 많은 날, 빈 날, 실패는 `MOCK_CASE=busy`, `empty`, `error`. 빈 날의 종류는 `MOCK_DAY=holiday`, `weekend`, `weekday`, `yearend`, `marketonly`, `unknown`. 통계 화면은 `MOCK_STATS=error`, `empty`, `nonotice`, `mixed`), `config/` 빌드 설정이 쓰는 코드(화면 코드에서 import하지 않는다). 그 밖의 폴더는 필요해질 때 만든다
- 명령은 `frontend/`에서: `npm run dev`, `lint`, `typecheck`, `format`, `npm test`, `npm run build`. 운영 빌드에는 `BACKEND_URL`이 필요하다 (`.env.example`)
- 경고도 린트 실패다. 규칙을 끄는 주석(`eslint-disable`)은 이유를 함께 적고, `react/no-danger`는 끄지 않는다 (REQ-WEB-32)
- TypeScript는 6.0, ESLint는 9에 묶여 있다. `eslint-config-next`와 `eslint-plugin-react`가 다음 버전을 지원할 때 올린다

## 테스트
- Vitest + React Testing Library. 테스트는 대상 파일 옆에 `{이름}.test.ts(x)`
- REQ는 `describe('REQ-WEB-25 …')`처럼 이름 앞에 적는다 (JUnit `@Tag` 대신). 케이스 이름은 한글 서술형
- 기본 환경은 node다. 컴포넌트 테스트는 파일 첫 줄에 `// @vitest-environment jsdom`
- 화면은 역할과 텍스트로 찾는다(`getByRole`). 스냅샷으로 문구를 고정하지 않는다

## 디자인
- 화면의 모양을 새로 만들거나 바꾸는 일은 `design-screen`으로 시안을 확정한 뒤 시작한다. 확정 시안은 `docs/design/mockups/`에 있고, 구현이 시안과 달라지면 이유를 알린다
- 화면을 만들거나 고치기 전에 `docs/DESIGN.md`(기준)와 `docs/PRODUCT.md`(맥락)를 읽는다. 표, 차트, 빈 화면, 도움말처럼 `DESIGN.md`에 답이 없으면 `docs/design/design-systems.md`에서 공통 기준을 찾고, 정하는 것은 사용자에게 묻는다
- 색, 글자 크기, 굵기, 모서리는 `src/app/globals.css`의 토큰만 쓴다. 임의 값(`text-[13px]`, `bg-[#…]`)을 쓰지 않는다. 기준이 맞지 않으면 `DESIGN.md`와 토큰을 함께 고친다

## 문구
- 화면 문구는 추적표(WEB, DIS 영역)와 `DESIGN.md`의 확정한 화면 문구, API 값만 쓴다. 제목, 버튼, 설명 문구를 새로 지어내지 않는다. 문구가 필요하면 사용자에게 묻는다
- 행동을 촉구하는 문구(버튼, 배너, 강조 문구)를 두지 않는다. 디자인 스킬이 제안한 문구도 같다 (절대 규칙 A)
- `frontend/src`의 `ts`, `tsx`, `js`, `jsx`, `md`, `mdx`, `json` 파일은 `check-compliance.sh`가 금지어로 검사한다. 코드 파일은 줄 전체 `//` 주석과 블록 주석만 빼고(줄 끝 `//` 주석은 검사한다), `md`, `mdx`, `json`은 줄 전체를 본다. 테스트 파일은 뺀다 (REQ-DIS-16). 목록은 `backend/src/main/resources/compliance/forbidden-words.txt` 하나다

## 숫자
- 보이는 숫자는 API의 표시 문자열(`…Text`)을 그대로 쓴다. 반올림, 단위 변환, 비율 계산을 하지 않는다. 목록 화면의 건수만 예외로 보이는 목록의 공시를 센다 (REQ-WEB-34, 절대 규칙 C)
- 원값은 차트 좌표에만 쓴다. 점 라벨, 툴팁, 표의 숫자는 `…Text`를 쓰고, 차트에 숫자 축 눈금을 두지 않는다(0 기준선만 둔다) (REQ-WEB-34)
- 표와 바뀌는 숫자에는 고정폭 숫자(`font-variant-numeric: tabular-nums`)를 써서 값이 바뀔 때 화면이 밀리지 않게 한다. 크게 쓰는 숫자는 `DESIGN.md`의 Typography를 따른다

## 면책
- 면책, 고지 문장을 코드에 쓰지 않는다. API가 준 값(`meta.disclaimer` 등)만 표시한다. 문장을 복사하면 `check-compliance.sh`가 실패한다 (REQ-DIS-15)
- 모든 페이지 푸터에 SHORT와 `/disclaimer` 링크(REQ-DIS-06), 통계 블록 바로 아래 통계 고지(REQ-DIS-07)
- 면책, 고지 값이 비었거나 받지 못했으면 통계 블록과 숫자를 그리지 않는다 (REQ-DIS-15)

## 출력
- 외부 문자열(회사명, 요약)은 JSX 텍스트 바인딩으로만 출력한다. `dangerouslySetInnerHTML` 금지 (REQ-WEB-32)

## 차트
- 차트로 보여주는 숫자는 표로도 제공한다 (REQ-WEB-16)
- `/stats`와 `/stats/{type}`는 네 기간의 평균과 중앙값을 0%에서 좌우로 뻗는 막대로 그린다. 눈금은 모든 유형, 시장, 기간을 통틀어 하나다. 기간을 선으로 잇거나 D+20 뒤를 그리지 않는다 (REQ-WEB-41)
- 막대는 네 창이 모두 노출되고 같은 기준(모두 시장별이거나 모두 ALL)일 때만 그린다. 아니면 표만 보인다. ALL로 대체한 창은 "전체 시장 기준"을 함께 보인다 (REQ-STAT-24, REQ-WEB-41)
- 통계와 함께 표본 수와 표본 기간을 보인다

## 라우트와 데이터
- 읽기 전용이다. 쓰기 요청(POST, PUT, DELETE)을 보내지 않는다 (REQ-WEB-02)
- 페이지는 서버 컴포넌트에서 API를 부르고, 재검증 주기는 추적표의 캐시 시간을 따른다 (REQ-WEB-29)
- 브라우저에서 부르는 API는 같은 출처의 `/api/*`만 쓴다 (REQ-WEB-25)
- 목업 데이터는 `src/mocks/`에만 두고 화면 코드에서 import하지 않는다. 로컬 개발은 목업을 별도 API 서버로 띄워 `BACKEND_URL`로 연결한다. 화면 코드가 목업을 불러오면 운영 빌드가 실패한다(`config/mock-guard.ts`). 목업을 돌려 부르지 못하게 화면 코드가 테스트 파일이나 `src` 밖 파일을 import해도 실패한다. 검사를 빠져나가는 변수 경로 `import(x)`와 파일 직접 읽기로 목업을 쓰지 않는다 (REQ-WEB-35, 절대 규칙 C)
- 목업의 면책, 고지 값은 실제 문장 대신 자리 표시 문자열(`[DISCLAIMER_SHORT]` 등)을 쓴다. 목업 폴더를 문구 센서에서 빼지 않는다 (REQ-DIS-15)
- 경로 변수는 형식을 검증하고 어긋나면 404 (`rceptNo` 14자리 숫자 REQ-WEB-12, `stockCode` 6자리 숫자 REQ-WEB-13)
