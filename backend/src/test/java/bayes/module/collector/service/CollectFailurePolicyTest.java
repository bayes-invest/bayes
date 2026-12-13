package bayes.module.collector.service;

import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.module.collector.dto.CollectFailureReaction;
import bayes.module.collector.fixture.PollPropertiesFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;

class CollectFailurePolicyTest {

    private final CollectFailurePolicy policy = new CollectFailurePolicy(PollPropertiesFixture.명세_기준());

    @Test
    @Tag("REQ-COL-20")
    void 요청_제한이면_알리고_다음_간격을_10분_이상으로_늘린다() {
        // given
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_RATE_LIMITED, ExternalSource.DART, false, null,
                "020");

        // when & then
        assertThat(policy.react(e)).isEqualTo(new CollectFailureReaction(true, false, Duration.ofMinutes(10)));
    }

    @Test
    @Tag("REQ-COL-21")
    void 인증_실패면_알리고_수집을_멈춘다() {
        // given
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_AUTH_FAILED, ExternalSource.DART, false, null,
                "010");

        // when & then
        assertThat(policy.react(e)).isEqualTo(new CollectFailureReaction(true, true, Duration.ZERO));
    }

    @Test
    @Tag("REQ-COL-22")
    void 점검이면_알리지_않고_5분_뒤에_다시_시도한다() {
        // given
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                "800");

        // when & then
        assertThat(policy.react(e)).isEqualTo(new CollectFailureReaction(false, false, Duration.ofMinutes(5)));
    }

    @Test
    @Tag("REQ-COL-23")
    void 재시도를_다_쓴_일시_장애면_회차만_포기하고_다음_주기는_그대로다() {
        // given
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_UNAVAILABLE, ExternalSource.DART, true, null,
                null);

        // when & then
        assertThat(policy.react(e)).isEqualTo(new CollectFailureReaction(false, false, Duration.ZERO));
    }

    @Test
    @Tag("REQ-COL-23")
    void 응답_해석_실패면_회차만_포기하고_다음_주기는_그대로다() {
        // given
        ExternalSourceException e = new ExternalSourceException(EXTERNAL_BAD_RESPONSE, ExternalSource.DART, false, null,
                "100");

        // when & then
        assertThat(policy.react(e)).isEqualTo(new CollectFailureReaction(false, false, Duration.ZERO));
    }
}
