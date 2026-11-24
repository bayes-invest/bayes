# 텔레그램 sendMessage 테스트 응답

## 합성 응답 (PLAN-34)

관리자 봇을 만들기 전(REQ-PRE-07)이라 실제 녹화본이 없다. `synthetic-*`는 Bot API 공식 문서의 응답 형식으로 만든 응답이다. 봇 이름, id, chat_id는 가짜다.

- 공통 형식: `ok`, `result`, `error_code`, `description`, `parameters` ([Making requests](https://core.telegram.org/bots/api#making-requests))
- `parameters.retry_after`: [ResponseParameters](https://core.telegram.org/bots/api#responseparameters)
- `result`의 Message 필드: [Message](https://core.telegram.org/bots/api#message)
- `description` 문구는 코드가 보지 않는다. 흔히 돌아오는 문구를 넣었다

| 파일 | 응답 |
|---|---|
| `synthetic-ok.json` | 200, `ok=true`, 보낸 Message |
| `synthetic-400.json` | 400, 없는 chat_id |
| `synthetic-403.json` | 403, 봇 차단 |
| `synthetic-429.json` | 429, `retry_after` 5초 |

## 남은 일

관리자 봇이 생기면 성공과 400(없는 chat_id) 응답을 실제로 녹화해 바꾼다. 녹화본에서 봇 토큰, chat_id, 사용자 이름을 지운다. 429와 403은 일부러 만들기 어려워 합성 응답을 유지한다.
