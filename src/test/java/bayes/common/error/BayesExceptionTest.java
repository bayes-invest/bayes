package bayes.common.error;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static bayes.common.error.ErrorCode.DISCLOSURE_NOT_FOUND;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-BASE-10")
class BayesExceptionTest {

    @Test
    void 오류_코드로_만들면_코드를_보존하고_메시지는_코드의_내부용_메시지다() {
        // when
        BayesException e = new BayesException(DISCLOSURE_NOT_FOUND);

        // then
        assertSoftly(s -> {
            s.assertThat(e.getErrorCode()).isEqualTo(DISCLOSURE_NOT_FOUND);
            s.assertThat(e.getMessage()).isEqualTo("공시 없음");
            s.assertThat(e.getCause()).isNull();
        });
    }

    @Test
    void 상세를_함께_주면_메시지_뒤에_상세를_붙인다() {
        // when
        BayesException e = new BayesException(DISCLOSURE_NOT_FOUND, "rceptNo=20261105000123");

        // then
        assertSoftly(s -> {
            s.assertThat(e.getErrorCode()).isEqualTo(DISCLOSURE_NOT_FOUND);
            s.assertThat(e.getMessage()).isEqualTo("공시 없음: rceptNo=20261105000123");
        });
    }

    @Test
    void 원인을_함께_주면_원인을_보존한다() {
        // given
        IllegalStateException cause = new IllegalStateException("역직렬화 실패");

        // when
        BayesException e = new BayesException(EXTERNAL_BAD_RESPONSE, cause);

        // then
        assertSoftly(s -> {
            s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_BAD_RESPONSE);
            s.assertThat(e.getMessage()).isEqualTo("외부 API 응답 해석 실패");
            s.assertThat(e.getCause()).isSameAs(cause);
        });
    }

    @Test
    void 비검사_예외다() {
        // when & then
        assertThat(RuntimeException.class).isAssignableFrom(BayesException.class);
    }
}
