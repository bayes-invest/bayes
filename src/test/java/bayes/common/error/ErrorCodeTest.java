package bayes.common.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-BASE-10")
class ErrorCodeTest {

    // 명세 §6.1 예외 계층
    static Stream<Arguments> 명세의_오류_코드() {
        return Stream.of(
                Arguments.of("INVALID_INPUT", "COM-001", "입력 값이 올바르지 않음"),
                Arguments.of("ILLEGAL_STATE_TRANSITION", "COM-002", "허용되지 않은 상태 전이"),
                Arguments.of("INTERNAL_ERROR", "COM-999", "내부 오류"),
                Arguments.of("DISCLOSURE_NOT_FOUND", "DSC-001", "공시 없음"),
                Arguments.of("STOCK_NOT_FOUND", "DSC-002", "종목 없음"),
                Arguments.of("EXTERNAL_AUTH_FAILED", "EXT-001", "외부 API 인증 실패"),
                Arguments.of("EXTERNAL_RATE_LIMITED", "EXT-002", "외부 API 호출 한도 초과"),
                Arguments.of("EXTERNAL_UNAVAILABLE", "EXT-003", "외부 API 일시 사용 불가"),
                Arguments.of("EXTERNAL_BAD_RESPONSE", "EXT-004", "외부 API 응답 해석 실패"),
                Arguments.of("RECIPIENT_BLOCKED", "EXT-005", "수신자가 봇을 차단"),
                Arguments.of("WATCHLIST_LIMIT_EXCEEDED", "BOT-001", "관심종목 한도 초과"),
                Arguments.of("UNKNOWN_STOCK_QUERY", "BOT-002", "종목 검색 결과 없음"));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("명세의_오류_코드")
    void 명세의_오류_코드와_내부용_메시지를_가진다(String name, String code, String message) {
        // when
        ErrorCode errorCode = ErrorCode.valueOf(name);

        // then
        assertSoftly(s -> {
            s.assertThat(errorCode.getCode()).isEqualTo(code);
            s.assertThat(errorCode.getMessage()).isEqualTo(message);
        });
    }

    @Nested
    @DisplayName("코드 체계는")
    class CodeFormat {

        @Test
        void 모든_코드가_영역_접두사_세_글자와_숫자_세_자리다() {
            // when & then
            assertThat(ErrorCode.values())
                    .extracting(ErrorCode::getCode)
                    .allMatch(code -> code.matches("^[A-Z]{3}-\\d{3}$"));
        }

        @Test
        void 코드가_서로_겹치지_않는다() {
            // when
            List<String> codes = Arrays.stream(ErrorCode.values()).map(ErrorCode::getCode).toList();

            // then
            assertThat(codes).doesNotHaveDuplicates();
        }
    }

    @Test
    void 코드와_메시지_외의_인스턴스_필드를_갖지_않는다() {
        // when
        List<String> instanceFields = Arrays.stream(ErrorCode.class.getDeclaredFields())
                .filter(field -> !field.isEnumConstant())
                .filter(field -> !field.isSynthetic())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .map(Field::getName)
                .toList();

        // then
        assertThat(instanceFields).containsExactlyInAnyOrder("code", "message");
    }
}
