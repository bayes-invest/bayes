---
description: 웹 모듈(컨트롤러, 화면용 View, 템플릿) 작성 규칙
paths:
  - "backend/src/main/java/bayes/module/web/**"
---

# Web

- 컨트롤러 → `{도메인}QueryService` → 화면 전용 View `record`. 엔티티를 화면이나 JSON에 넘기지 않는다. 퍼센트, 억 원 같은 표시 형식은 View 팩토리에서 끝낸다
- 읽기 전용이다. 쓰기 엔드포인트(POST, PUT, DELETE)를 만들지 않는다. 텔레그램 Webhook은 웹 모듈이 아니라 앱 쪽 별도 진입점
- 외부 문자열(회사명, 요약)은 이스케이프되는 출력만 쓴다. Thymeleaf면 `th:text`만, `th:utext` 금지
- 경로 변수는 형식을 검증하고, 어긋나면 404
- 차트로 보여주는 숫자는 표로도 제공한다
- 404, 500은 `@ControllerAdvice`에서 분리하고 스택트레이스를 노출하지 않는다
- 라우트 목록, 캐시 시간, 페이지 구성은 추적표 WEB 영역을 따른다
- 면책 문구, 권유 표현은 `compliance.md`
