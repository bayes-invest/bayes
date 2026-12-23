---
description: 시크릿의 보관 위치, 이름, 에이전트 규칙
---

# Secret Convention

## 보관 위치

| 값 | 위치 |
|---|---|
| 서비스 키 (DART, 공공데이터포털, 텔레그램, LLM, DB 비밀번호) | 운영 서버의 `secrets/` 아래 서비스별 파일(권한 600), 파일 마운트로 주입 (REQ-OPS-24). 레포에는 키 이름만 있는 `backend/.env.example` |
| 배포용 SSH 키, 레지스트리 토큰 | GitHub Secrets |
| `NOTION_TOKEN`, `NOTION_PARENT_PAGE_ID`, `NOTION_PROGRESS_DB_ID` | GitHub Secrets (`sync-notion.yml`용. 없으면 워크플로가 경고만 내고 건너뛴다) |
| 로컬 개발 키, research 전용 KIS 키(`KIS_APP_KEY`, `KIS_APP_SECRET`, ADR-0008) | 개발자 셸 환경변수 또는 로컬 `.env`. KIS 키는 운영 `secrets/`에 두지 않는다 |

`backend/.env.example`은 골격 이슈에서 만든다. 새 키는 이 파일에 먼저 추가한다.

## 에이전트 규칙

- `.env`, `secrets/`, 키 파일을 읽지 않고, `printenv`나 `echo $KEY`로 값을 출력하지 않는다 (훅이 차단)
- 값이 필요한 작업(골든 스냅샷 수집 등)은 사용자에게 셸 환경변수로 주입해 달라고 요청한다
- 녹화한 외부 응답(WireMock, 골든)과 `research/`의 스냅샷, 노트북 출력에서 인증 값을 지운 뒤 커밋한다
- 로그에 인증 값을 남기지 않는다. 텔레그램 봇 토큰은 URL 경로에, DART 인증키는 쿼리에 들어가므로 URL 로깅을 조심한다 (`client.md`)
