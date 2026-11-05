package bayes.common.error;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@Tag("REQ-BASE-11")
class ExternalSourceExceptionTest {

    @Test
    void 오류_코드와_출처와_재시도_여부를_보존한다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                null);

        // then
        assertSoftly(s -> {
            s.assertThat(e.getErrorCode()).isEqualTo(EXTERNAL_UNAVAILABLE);
            s.assertThat(e.getSource()).isEqualTo(ExternalSource.DART);
            s.assertThat(e.isRetryable()).isTrue();
        });
    }

    @Test
    void 공통_예외를_상속한다() {
        // when & then
        assertThat(BayesException.class).isAssignableFrom(ExternalSourceException.class);
    }

    @Test
    void 상대가_재시도_시각을_알려주지_않으면_재시도_대기는_비어_있다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                null);

        // then
        assertThat(e.getRetryAfter()).isEmpty();
    }

    @Test
    void 상대가_재시도_시각을_알려주면_그_값을_돌려준다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_RATE_LIMITED, ExternalSource.TELEGRAM, true,
                Duration.ofSeconds(30), null);

        // then
        assertThat(e.getRetryAfter()).contains(Duration.ofSeconds(30));
    }

    @Test
    void 외부_상태_코드가_없으면_비어_있다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                null);

        // then
        assertThat(e.getExternalStatus()).isEmpty();
    }

    @Test
    void 외부_상태_코드가_있으면_그_값을_돌려준다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                "800");

        // then
        assertThat(e.getExternalStatus()).contains("800");
    }

    @Test
    void 메시지에_출처와_외부_상태_코드를_붙인다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_RATE_LIMITED, ExternalSource.DART, false, null,
                "020");

        // then
        assertThat(e.getMessage()).isEqualTo("외부 API 호출 한도 초과: source=DART, status=020");
    }

    @Test
    void 외부_상태_코드가_없으면_메시지에_출처만_붙인다() {
        // when
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                null);

        // then
        assertThat(e.getMessage()).isEqualTo("외부 API 일시 사용 불가: source=DART");
    }
}
