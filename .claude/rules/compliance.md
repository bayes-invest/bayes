---
description: 사용자에게 보이는 문구(템플릿, 메시지, 요약 프롬프트, 폴백, 봇 응답, 프론트 화면 문구) 작성 규칙
paths:
  - "**/src/main/resources/templates/**"
  - "**/src/main/resources/prompts/**"
  - "**/fallback*.yml"
  - "**/messages*.properties"
  - "backend/src/main/java/bayes/module/notifier/**"
  - "backend/src/main/java/bayes/module/summary/**"
  - "**/Disclaimer.java"
  - "backend/src/main/resources/compliance/**"
  - "frontend/src/**"
---

# Compliance

Bayes는 "추천이 아니라 검증 가능한 사실 + 과거 통계"만 준다. 문구 하나가 이 전제를 깰 수 있다 (절대 규칙 A~D).

## 금지어

- 목록은 `backend/src/main/resources/compliance/forbidden-words.txt` 하나다. 요약 검증기, 빌드 테스트, `check-compliance.sh`가 모두 이 파일을 읽는다. 코드에 별도 목록을 만들지 않는다
- `!`로 시작하는 줄은 **허용 복합어**다 (`!공개매수`). 검사 전에 허용어를 먼저 지운다. 공시 원문 용어가 금지어에 걸려 요약이 매번 폴백되는 걸 막는다
- 문구가 금지어에 걸리면 **금지어를 지우지 말고** 중립 표현으로 바꾼다. 허용어를 추가해야 하면 사용자 승인을 받는다 (`protect-files.sh`가 확인을 요청한다)

## 면책

- `Disclaimer` 상수만 참조한다. 템플릿에서도 상수를 참조하고 문장을 직접 타이핑하지 않는다
- 프론트엔드는 면책, 고지 문장을 코드에 두지 않고 API가 준 값만 쓴다 (REQ-DIS-15)
- 면책 문구는 금지어를 부정문으로 담는다("추천하지 않습니다"). 그래서 **금지어 검사는 본문에 하고, 면책은 검사를 통과한 본문 뒤에 붙인다.**
  `Disclaimer.java`는 문구 센서에서 제외하고 compliance-reviewer가 본다 (OQ-10)

## 숫자

- 사용자에게 보이는 숫자는 파서 값이나 통계 테이블 값만 쓴다
- LLM 출력에 확정 값에 없는 숫자가 있으면 폴백한다

## 채널과 봇

- 봇은 명령어 외 입력에 도움말 안내만 돌려준다. 대화형 응답 기능을 추가하지 않는다

## 출력

- 텔레그램 HTML 메시지와 웹 출력의 외부 문자열(회사명, 요약)은 이스케이프한다

## 검토

- 금지어와 면책 복사는 `bash .claude/scripts/check-compliance.sh`가 검사한다 (커밋 전, CI). `frontend/src`의 화면 문구도 대상이다 (REQ-DIS-16)
- 문구를 바꾸면 compliance-reviewer에게 검토를 맡긴다
- 구체 문구(통계 표현, 고지 문장, 면책 본문)는 추적표 DIS, SND, WEB 영역을 따른다
