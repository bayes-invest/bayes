package bayes.module.web;

import bayes.common.error.ErrorCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class ApiErrorStatusTest {

    @ParameterizedTest
    @EnumSource(names = {"DISCLOSURE_NOT_FOUND", "STOCK_NOT_FOUND"})
    @Tag("REQ-BASE-30")
    void 공시나_종목이_없으면_404다(ErrorCode errorCode) {
        // when & then
        assertThat(ApiErrorStatus.of(errorCode)).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @ParameterizedTest
    @EnumSource(names = "EXTERNAL_.*", mode = EnumSource.Mode.MATCH_ALL)
    @Tag("REQ-BASE-31")
    void 외부_오류는_503이다(ErrorCode errorCode) {
        // when & then
        assertThat(ApiErrorStatus.of(errorCode)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    // 경로 변수와 쿼리 값의 형식 오류는 요청을 받는 자리에서 404, 400으로 끝난다. 여기까지 온 INVALID_INPUT은 안쪽 오류다
    @ParameterizedTest
    @EnumSource(names = "^(?!EXTERNAL_|DISCLOSURE_NOT_FOUND$|STOCK_NOT_FOUND$).*", mode = EnumSource.Mode.MATCH_ALL)
    @Tag("REQ-BASE-32")
    void 그_밖의_오류는_500이다(ErrorCode errorCode) {
        // when & then
        assertThat(ApiErrorStatus.of(errorCode)).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
