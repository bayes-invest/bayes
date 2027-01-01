---
description: 외부 연동 client 모듈(DART, 공공데이터포털, 텔레그램, LLM) 작성 규칙
paths:
  - "backend/src/main/java/bayes/client/**"
---

# Client

## 호출

- Spring `RestClient`를 직접 쓴다. client마다 별도 `RestClient` 빈
- 연결 타임아웃과 읽기 타임아웃을 client마다 명시한다. 기본값(무제한) 금지
- 엔드포인트와 필드명은 공식 문서 기반 매핑표(추적표 PRE 영역)에 있는 것만 쓴다. 공시 원문의 코드와 라벨은 실제 응답으로 확인한 매핑표(`research/dart/RESULT.md`)에 있는 것만 쓴다 (REQ-CLS-38). 그럴듯한 필드명을 지어내지 않는다

## 재시도, 호출 한도, 차단

- Resilience4j(Retry, RateLimiter, CircuitBreaker, TimeLimiter)로 **client 계층에서만** 건다. 한도 값은 설정값
- 서비스는 재시도 여부를 모른다. 서비스에서도 재시도하면 client 재시도와 곱해진다
- 텔레그램 발송 한도는 Redis 토큰 버킷으로 따로 둔다 (재시작해도 상태 유지, app-server의 봇 응답과 app-sender가 공유. 구현은 persistence, ADR-0006)

## 경계

- 외부 응답 DTO는 client 안 `dto/`에만 둔다. 포트 밖으로는 도메인 타입으로 바꿔 내보낸다
- 외부 오류 코드(HTTP 상태, DART 본문 `status`, 텔레그램 `retry_after`)는 client 안에서 해석해 `ExternalSourceException(source, retryable)`로 바꾼다
- `ExternalSourceException`의 외부 상태와 detail에는 형식을 검사한 상태 코드, 예외 클래스 이름, 고정 문구만 넣는다. 외부 응답의 원문(설명 문구, 형식이 다른 상태 값)과 Spring 예외 메시지는 넣지 않는다. 이 메시지는 관리자 알림과 로그로 그대로 나간다

## 인증 값 마스킹

로깅 인터셉터 하나에서 요청과 응답 로그의 인증 값을 가린다: DART `crtfc_key`, 공공데이터포털 `serviceKey`, 텔레그램 봇 토큰.

- 텔레그램 봇 토큰은 **URL 경로**(`/bot{토큰}/sendMessage`), DART와 공공데이터포털 인증키는 **쿼리 파라미터**에 들어간다. 헤더 마스킹만으로는 가려지지 않는다
- KRX는 더 부르지 않지만(ADR-0010) `AUTH_KEY` 헤더와 쿼리는 계속 가린다
- KIS 키는 서비스에서 쓰지 않는다. `research/`에서만 쓴다 (ADR-0008)
- 이 인터셉터에는 단위 테스트를 반드시 둔다

## 테스트

모든 client는 녹화한 실제 응답으로 WireMock 계약 테스트를 가진다. 녹화본에서 인증 값을 지운다.
