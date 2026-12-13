# [PLAN-64] Next.js 프론트엔드 전환 결정(ADR-0009)과 추적표 갱신

> 이슈: #64 / 브랜치: docs/64-adr-nextjs-frontend
> 요구사항: REQ-WEB-01, REQ-WEB-03, REQ-WEB-06, REQ-WEB-14, REQ-WEB-23 (폐기와 대체), REQ-WEB-16, REQ-WEB-19, REQ-WEB-20, REQ-WEB-24, REQ-WEB-25, REQ-WEB-27, REQ-DIS-04, REQ-DIS-06, REQ-DIS-07, REQ-DIS-08, REQ-DIS-11

## 목표
웹 화면을 Thymeleaf + htmx에서 Next.js 프론트엔드(`frontend/`, Vercel)로 바꾸는 결정을 ADR-0009로 남기고, 추적표와 하네스가 프론트 코드를 처음부터 같은 규칙으로 검사하게 한다.
프론트엔드 코드와 API 구현은 이 작업에 넣지 않는다.

## 이미 정한 것 (2026-12-13, 사용자 확인)
- React 학습과 포트폴리오 목적으로 Next.js(App Router, TypeScript)를 같은 레포 `frontend/`에 둔다
- 배포는 Vercel(Hobby). 비상업 운영(ADR-0008)이라 Hobby 조건과 맞는다
- Spring은 JSON API만 제공한다. 브라우저는 Next.js rewrites로 같은 출처의 `/api/*`를 부른다 (REQ-WEB-25 유지)
- API는 원값과 표시 문자열을 함께 내려준다(`meanCar`, `meanCarText`). 숫자 형식은 Java 포맷터 하나가 만든다. 반올림 자릿수는 OQ-15에서 정한다
- `/stats/{type}` 곡선은 저장된 4개 시점(D0, D+1, D+5, D+20)을 직선과 점 표시로 잇는다. 매끄럽게 하거나 D+20 뒤로 늘이지 않는다
- 개발 도구: impeccable, Vercel react-best-practices, composition-patterns, web-design-guidelines, typescript-lsp, next-devtools-mcp, chrome-devtools-mcp, 내장 dataviz. 다듬기 단계에서 fix-layout-shift. 설치는 뼈대 이슈에서

## 영향 범위
- 신규: `docs/adr/0009-nextjs-frontend.md`
- 신규: `.claude/rules/frontend.md` - `frontend/**`에 적용. 문구, 숫자, 면책, 출력 이스케이프, 차트, 경로 변수, 데이터 갱신 규칙 (폴더 구조, 린트, 테스트 규칙은 뼈대 이슈에서 더한다)
- 수정: `.claude/spec/requirements.md`
  - 폐기와 대체: WEB-01 → WEB-29(스택), WEB-03 → WEB-30(htmx 대신 30초 갱신), WEB-06 → WEB-31(4개 시점 곡선), WEB-14 → WEB-32(`th:utext` 대신 `dangerouslySetInnerHTML` 금지), WEB-23 → WEB-33(곡선 API 4개 시점)
  - 신설: WEB-34(API 원값과 표시 문자열, 프론트는 숫자를 가공하지 않는다), DIS-15(프론트는 면책, 고지 문장을 갖지 않고 API 값만 쓴다), DIS-16(`frontend/src` 화면 문구 금지어 검사)
  - 수정: WEB-20 검증 방법(배치 → 단위. sitemap을 프론트가 하루 단위로 다시 만든다)
- 수정: `.claude/rules/web.md` - 템플릿 대신 JSON API 기준. 표시 문자열은 View 팩토리에서 만든다는 기존 규칙을 WEB-34에 연결
- 수정: `.claude/rules/compliance.md` - 적용 경로에 `frontend/src/**`, 면책 항목에 DIS-15
- 수정: `.claude/scripts/check-compliance.sh` - `frontend/src`의 `.ts`, `.tsx` 검사(D2), 면책 복사 검사 범위에 `frontend/src`
- 수정: `.claude/CLAUDE.md` 기술 스택, `.claude/skills/open-pr/SKILL.md`와 `.claude/agents/compliance-reviewer.md`의 문구 리뷰 대상에 프론트 화면 문구
- 수정: `docs/adr/README.md` 목록
- 변경 없음: 백엔드 코드, OQ-14, OQ-15(열린 채로 둔다), ADR-0004(백엔드 배포는 그대로)

## 구현 계획
> 메인 코드가 없어 작업 순서로 적는다.

1. **ADR-0009**: 맥락(REQ-WEB-01을 SSR로 정한 이유인 SEO, 모바일 성능, 읽기 전용과 그것을 Next.js에서 지키는 방법), 결정, 대안과 기각 이유, 영향
   - 렌더링: 서버 컴포넌트가 API를 불러 HTML을 만든다. 페이지 재검증 주기는 추적표의 캐시 시간을 따른다(`/` 30초, `/d` 5분, `/stats` 1시간 등). SEO 요구(WEB-19, WEB-20)와 성능 요구(WEB-27)를 서버 렌더링으로 지킨다
   - `/`의 30초 갱신은 클라이언트에서 같은 출처 API를 다시 부른다 (WEB-30)
   - 백엔드는 ADR-0004 서버에 그대로 두고, Vercel이 부를 수 있는 외부 HTTPS 주소가 필요하다(ADR-0004 전제 조건 "외부 HTTPS"와 같은 항목)
2. **추적표** (위 목록): 폐기 행은 상태를 `폐기`로, 요구사항 끝에 `→ 대체 ID`. 새 행의 출처는 `ADR-0009`
3. **규칙**: `frontend.md` 신설, `web.md`, `compliance.md`
4. **문구 센서** (DIS-15, DIS-16): `check-compliance.sh`
5. **문서와 리뷰 기준**: CLAUDE.md, open-pr, compliance-reviewer, ADR 목록

## 결정 필요
- [x] D1 면책, 고지 문장을 프론트에 전달하는 방법 - (A) API가 모두 내려준다. SHORT는 `meta.disclaimer`(DIS-08), LONG과 통계 고지는 API로 받는다(구체 경로는 API 이슈에서). 프론트 코드에는 문장이 없다 / (B) 빌드 때 `Disclaimer.java`에서 TypeScript 상수 파일을 생성한다 / (C) 프론트에 상수를 두고 Java 값과 같은지 테스트로 맞춘다. 추천 (A)
  - (A): 출처가 `Disclaimer` 하나로 남고(절대 규칙 B), 센서는 "프론트에 문장이 있으면 실패"로 단순하다. 정적 페이지(`/disclaimer`)도 API를 불러야 한다
  - (B): 출처는 하나지만 프론트 빌드가 백엔드 소스에 묶이고, Vercel 빌드에서 생성 단계를 따로 돌려야 한다
  - (C): 문장이 두 곳에 생겨 절대 규칙 B와 어긋난다
  - **결정: (A) (2026-12-13)**
- [x] D2 문구 센서를 프론트로 넓히는 시점 - (A) 이 작업에서 넓힌다(프론트 파일이 아직 없어 검사 대상은 0개, 임시 파일로 동작 확인) / (B) 뼈대 이슈에서 넓힌다. 추천 (A)
  - (A): 프론트 첫 커밋부터 금지어와 면책 복사를 검사한다. 검사 방식: `.ts`, `.tsx`의 주석 줄을 뺀 줄 전체(문자열과 JSX 텍스트 포함). 테스트 파일(`*.test.*`, `*.spec.*`, `__tests__/`)은 뺀다. 면책 문장을 검증하는 테스트가 있기 때문
  - (B): 뼈대 이슈가 커지고, 그 사이 규칙과 센서가 어긋난다
  - **결정: (A) (2026-12-13)**. 사용자 질문 "백엔드에 규칙이 있는데 프론트도 검사해야 하나"에 대한 답: 프론트 코드에 직접 쓰는 화면 문구(제목, 라벨, 안내, 방법론 설명)는 Thymeleaf였다면 `templates/`에 있어 이미 검사 대상이었다. 넓히지 않으면 그 문구가 검사 밖으로 빠진다. 목록은 `forbidden-words.txt` 하나를 그대로 쓴다

## 검증

> 먼저 테스트 확인: 해당 없음 (메인 코드가 없다. 센서 동작은 임시 파일로 확인한다)

| REQ | 계층 | 순서 | 확인 | 시나리오 |
|---|---|---|---|---|
| REQ-DIS-16 | 센서 | 나중 | `check-compliance.sh` + 임시 파일 | `frontend/src/app/page.tsx`의 JSX 텍스트에 금지어 → 실패. 같은 단어가 주석 줄에만 있으면 통과. `*.test.tsx`에 있으면 통과 |
| REQ-DIS-15 | 센서 | 나중 | `check-compliance.sh` + 임시 파일 | `frontend/src`에 `Disclaimer` SHORT 문장을 복사 → 실패 |
| REQ-DIS-11 | 센서 | 나중 | `check-compliance.sh` | 기존 백엔드 검사가 그대로 통과하고, 백엔드 임시 파일 금지어로 여전히 실패 |
| - | 하네스 | 나중 | `test-hooks.sh` | 통과 |
| - | 문서 | 나중 | 추적표 대조 | 폐기 5행의 대체 ID가 모두 존재하고, 새 행 ID가 겹치지 않는다 |

## Deviation Log
- `.claude/spec/README.md` "진행 결정" 표에 이번 결정 한 줄을 더했다 (ADR-0008 결정도 같은 표에 있다)
- REQ-DIS-16은 이 작업에서 센서를 넓히고 임시 파일로 확인해 `DONE`으로 두었다. REQ-DIS-15는 센서 부분만 있고 단위(프론트가 API 값을 쓰는지)는 뼈대, 화면 이슈에서 확인하므로 `TODO`
- `web.md`의 "차트 숫자를 표로도" 줄은 화면 규칙이라 `frontend.md`로 옮겼다
- 리뷰 반영(logic, compliance 모두 "사용자 결정 필요", 2026-12-13 사용자 확정, 모두 추천안):
  - 곡선: 네 창이 모두 노출되고 같은 기준(모두 시장별이거나 모두 ALL)일 때만 그리고 아니면 표만. x축은 거래일 비례, 눈금은 네 시점만 (REQ-WEB-31). 곡선 API에 창마다 노출, ALL 대체 여부 (REQ-WEB-33)
  - 차트에 숫자 축 눈금을 두지 않는다. 점 라벨, 툴팁, 표는 표시 문자열 (REQ-WEB-34)
  - 센서 범위: `frontend/src`의 `ts`, `tsx`, `js`, `jsx`, `md`, `mdx`, `json` (D2의 `.ts`, `.tsx`를 넓힘). 화면 코드와 문구 파일은 `frontend/src`에 둔다 (REQ-DIS-16)
  - 면책, 고지 값을 받지 못하면 통계 블록을 그리지 않는다 (REQ-DIS-15)
  - 목업 데이터는 테스트와 로컬에서만, 운영 빌드가 불러오면 실패 (장치는 뼈대 이슈)
  - 센서 빈틈 수정: 한 줄 안의 주석은 지우고 나머지를 검사, `*`로 시작하는 줄은 블록 주석 안일 때만 건너뜀. 프론트 면책 복사는 공백과 줄바꿈을 지우고 비교
  - 미룬 것을 기록: 프론트 코드의 리뷰어 배정(뼈대 이슈), sitemap용 공시 목록 API(API 이슈)
  - spec README 진행 결정 표 날짜 순서 바로잡음
- 리뷰 반영 뒤 확인: 임시 파일 시나리오 15개 모두 기대대로(한 줄 안 주석 뒤 금지어 실패, `*` 시작 화면 텍스트 실패, 여러 줄 블록 주석과 JSDoc 통과, 두 줄로 나눈 면책 복사 실패, mdx, json 금지어 실패, `'/api/*'` 문자열 다음 줄 금지어 실패 포함). 백엔드 검사와 `test-hooks.sh` 그대로 통과
- 재리뷰 반영(logic, compliance 모두 "수정 필요", 사용자 승인):
  - 센서 속도: 줄마다 `sed`를 띄우던 주석 제거를 bash 안에서 처리. 300줄 tsx 검사 약 12초 → 1.5초
  - `md`, `mdx`, `json`은 JS 주석 규칙 없이 줄 전체 검사(`/*`로 시작하는 본문 줄 뒤를 놓치던 문제)
  - 문서를 실제 동작에 맞춤: 코드 파일은 줄 전체 `//` 주석과 블록 주석만 빼고 줄 끝 `//` 주석은 검사한다 (REQ-DIS-16)
  - 목업의 면책, 고지 값은 자리 표시 문자열, 목업 폴더를 센서에서 빼지 않는다 (`frontend.md`)
  - ALL로 대체한 창은 곡선과 표에서 "전체 시장 기준"을 보인다 (REQ-WEB-31, REQ-STAT-24)
- 재리뷰 반영 뒤 확인: 시나리오 18개 모두 기대대로(md의 `/*` 다음 줄 금지어 실패, 줄 끝 `//` 주석 금지어 실패, 블록 주석 닫은 뒤 같은 줄 금지어 실패 추가). 백엔드 검사, `test-hooks.sh` 통과
- 확인 결과(첫 구현): 문구 센서 임시 파일 시나리오 7개 모두 기대대로(JSX 텍스트 금지어 실패, `.ts` 문자열 금지어 실패, 주석 줄만 있으면 통과, 테스트 파일 무시, 프론트에 면책 문장 복사 실패, 테스트 파일의 면책 문장 무시, 백엔드 템플릿 금지어 여전히 실패). `test-hooks.sh` 통과. 추적표 ID 중복 없음, 폐기 5행의 대체 ID 모두 존재
