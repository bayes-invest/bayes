---
description: 프론트엔드(Next.js) 작성 규칙. 화면 문구, 숫자, 면책, 출력, 차트, 라우트
paths:
  - "frontend/**"
---

# Frontend

ADR-0009. 폴더 구조, 린트, 테스트 규칙은 뼈대 이슈에서 더한다.

## 문구
- 화면 문구는 추적표(WEB, DIS 영역)에 있는 문구나 API 값만 쓴다. 제목, 버튼, 설명 문구를 새로 지어내지 않는다. 문구가 필요하면 사용자에게 묻는다
- 행동을 촉구하는 문구(버튼, 배너, 강조 문구)를 두지 않는다. 디자인 스킬이 제안한 문구도 같다 (절대 규칙 A)
- `frontend/src`의 문자열과 JSX 텍스트는 `check-compliance.sh`가 금지어로 검사한다(주석 줄, 테스트 파일 제외) (REQ-DIS-16). 목록은 `backend/src/main/resources/compliance/forbidden-words.txt` 하나다

## 숫자
- 보이는 숫자는 API의 표시 문자열(`…Text`)을 그대로 쓴다. 반올림, 단위 변환, 비율 계산을 하지 않는다 (REQ-WEB-34, 절대 규칙 C)
- 원값은 차트 좌표에만 쓴다
- 숫자에는 고정폭 숫자(`font-variant-numeric: tabular-nums`)를 써서 값이 바뀔 때 글자 폭이 달라져 화면이 밀리지 않게 한다

## 면책
- 면책, 고지 문장을 코드에 쓰지 않는다. API가 준 값(`meta.disclaimer` 등)만 표시한다. 문장을 복사하면 `check-compliance.sh`가 실패한다 (REQ-DIS-15)
- 모든 페이지 푸터에 SHORT와 `/disclaimer` 링크(REQ-DIS-06), 통계 블록 바로 아래 통계 고지(REQ-DIS-07)

## 출력
- 외부 문자열(회사명, 요약)은 JSX 텍스트 바인딩으로만 출력한다. `dangerouslySetInnerHTML` 금지 (REQ-WEB-32)

## 차트
- 차트로 보여주는 숫자는 표로도 제공한다 (REQ-WEB-16)
- `/stats/{type}` 곡선은 D0, D+1, D+5, D+20 네 점을 직선과 점 표시로 잇는다. 곡선 보간, D+20 뒤 연장, 추세선을 쓰지 않는다 (REQ-WEB-31)
- 통계와 함께 표본 수와 표본 기간을 보인다

## 라우트와 데이터
- 읽기 전용이다. 쓰기 요청(POST, PUT, DELETE)을 보내지 않는다 (REQ-WEB-02)
- 페이지는 서버 컴포넌트에서 API를 부르고, 재검증 주기는 추적표의 캐시 시간을 따른다 (REQ-WEB-29)
- 브라우저에서 부르는 API는 같은 출처의 `/api/*`만 쓴다 (REQ-WEB-25)
- 경로 변수는 형식을 검증하고 어긋나면 404 (`rceptNo` 14자리 숫자 REQ-WEB-12, `stockCode` 6자리 숫자 REQ-WEB-13)
