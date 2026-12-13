# 텔레그램 sendMessage 테스트 응답

## 실제 녹화 (2026-11-24)

관리자 봇으로 녹화했다. 녹화할 때 응답의 chat, from(봇)의 id, 이름, username을 가짜 값으로 바꿨고, 저장 전에 토큰, 봇 id(토큰 앞자리), chat_id가 남지 않았는지 검사했다. 토큰은 요청 경로에만 실리고 응답 본문에는 들어가지 않는다.

| 파일 | 요청 | 응답 |
|---|---|---|
| `ok.json` | 관리자 chat_id로 `text` 전송(parse_mode 없음) | 200, `ok=true`, 보낸 Message(1:1 대화라 `chat.type=private`) |
| `400.json` | 없는 chat_id(`1`) | 400, `Bad Request: chat not found` |

녹화로 알게 된 응답의 특징:

- 오류 응답 본문은 `{"ok", "error_code", "description"}` 세 필드다. 코드는 HTTP 상태만 본다
- 1:1 대화의 `chat`에는 `title`이 없고 `first_name`, `type`이 온다

## 합성 응답

일부러 만들기 어려운 응답은 Bot API 공식 문서의 형식으로 만들었다. 봇 이름, id는 가짜다.

- 공통 형식: `ok`, `result`, `error_code`, `description`, `parameters` ([Making requests](https://core.telegram.org/bots/api#making-requests))
- `parameters.retry_after`: [ResponseParameters](https://core.telegram.org/bots/api#responseparameters)
- `description` 문구는 코드가 보지 않는다. 흔히 돌아오는 문구를 넣었다

| 파일 | 응답 |
|---|---|
| `synthetic-403.json` | 403, 봇 차단 |
| `synthetic-429.json` | 429, `retry_after` 5초 |
