---
description: 원본 기획 문서의 위치, 레포와 Notion 사이의 동기화 방향
---

# 명세 출처

| 문서 | 원본 |
|---|---|
| 서비스 기획서 | https://app.notion.com/p/3e24c7fd3dd180d0a713c19ab7b51280 |
| 기능 명세서 | https://app.notion.com/p/3e24c7fd3dd180ed816bd8539d073a1b |

## 현재 단계: 확정 전

원본은 Notion이다. 문서를 고치면 `sync-spec`으로 `requirements.md`를 갱신한다.
두 문서가 서로 다르면 `sync-spec`이 충돌마다 사용자에게 묻는다. 우선순위 규칙은 확정 시점에 정한다.
`sync-notion.yml`은 이미 설치되어 있어, 확정 전에도 `develop` 머지 시 아래 두 자동 생성 페이지를 갱신한다. 기획서와 명세서 본문은 건드리지 않는다.
`develop`에 PR이 머지되면 같은 워크플로가 진행사항 DB에 한 행(PR 제목, 머지일, 본문의 REQ ID, PR 주소)을 남긴다.

### 충돌 결정

`sync-spec`이 사용자 답을 한 줄씩 남긴다.

| 날짜 | 항목 | 기획서 | 명세서 | 결정 |
|---|---|---|---|---|

## 확정 후

기획을 확정하면 `requirements.md` 맨 위의 기준 문서 줄을 `확정`으로 바꾸고, 이 절의 단계 표시도 바꾼다.

- 원본은 `requirements.md`와 `open-questions.md`로 넘어온다 (SSOT)
- 요구사항 변경은 이슈 → 계획서 → 구현 → 같은 작업에서 추적표 갱신으로 흐른다
- `develop` 머지 시 `sync-notion.yml`이 Notion의 "요구사항 추적표", "열린 질문" 페이지를 통째로 다시 쓴다
- Notion의 두 자동 생성 페이지는 직접 고치지 않는다. 기획서 본문은 기록으로 남는다
- `sync-spec`은 더 이상 쓰지 않는다

## 문서와 코드가 어긋날 때

`requirements.md`를 기준으로 삼고, 어긋난 사실을 사용자에게 보고한다.
