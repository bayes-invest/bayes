package bayes.common.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 명세 §6.1. 메시지는 로그와 관리자 알림용이다. HTTP 상태는 bayes.module.web에서만 매핑한다 (REQ-BASE-29)
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Common
    INVALID_INPUT("COM-001", "입력 값이 올바르지 않음"),
    ILLEGAL_STATE_TRANSITION("COM-002", "허용되지 않은 상태 전이"),
    INTERNAL_ERROR("COM-999", "내부 오류"),
    // Disclosure
    DISCLOSURE_NOT_FOUND("DSC-001", "공시 없음"),
    STOCK_NOT_FOUND("DSC-002", "종목 없음"),
    // External
    EXTERNAL_AUTH_FAILED("EXT-001", "외부 API 인증 실패"),
    EXTERNAL_RATE_LIMITED("EXT-002", "외부 API 호출 한도 초과"),
    EXTERNAL_UNAVAILABLE("EXT-003", "외부 API 일시 사용 불가"),
    EXTERNAL_BAD_RESPONSE("EXT-004", "외부 API 응답 해석 실패"),
    RECIPIENT_BLOCKED("EXT-005", "수신자가 봇을 차단"),
    EXTERNAL_NOT_FOUND("EXT-006", "외부 API에 아직 없는 자료"),
    // Bot
    WATCHLIST_LIMIT_EXCEEDED("BOT-001", "관심종목 한도 초과"),
    UNKNOWN_STOCK_QUERY("BOT-002", "종목 검색 결과 없음");

    private final String code;
    private final String message;
}
