package bayes.module.collector.config;

import bayes.module.collector.fixture.PollPropertiesFixture;
import bayes.module.collector.fixture.RoundPropertiesFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("REQ-BASE-36")
class CollectorPollPropertiesTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static CollectorPollProperties 피크(LocalTime start, LocalTime end) {
        return new CollectorPollProperties(Duration.ofSeconds(60), Duration.ofMinutes(10), Duration.ofMinutes(30),
                start, end, Duration.ofMinutes(10), Duration.ofMinutes(5));
    }

    @Test
    void 명세_기준_주기_설정은_통과한다() {
        // when & then
        assertThat(VALIDATOR.validate(PollPropertiesFixture.명세_기준())).isEmpty();
    }

    @Test
    void 피크_시작이_피크_끝과_같으면_실패한다() {
        // when & then
        assertThat(VALIDATOR.validate(피크(LocalTime.of(7, 0), LocalTime.of(7, 0)))).isNotEmpty();
    }

    @Test
    void 피크_시작이_피크_끝보다_늦으면_실패한다() {
        // when & then
        assertThat(VALIDATOR.validate(피크(LocalTime.of(20, 0), LocalTime.of(7, 0)))).isNotEmpty();
    }

    @Test
    void 간격이_0이면_실패한다() {
        // given
        CollectorPollProperties zero = new CollectorPollProperties(Duration.ZERO, Duration.ofMinutes(10),
                Duration.ofMinutes(30), LocalTime.of(7, 0), LocalTime.of(20, 0), Duration.ofMinutes(10),
                Duration.ofMinutes(5));

        // when & then
        assertThat(VALIDATOR.validate(zero)).isNotEmpty();
    }

    @Test
    void 명세_기준_회차_설정은_통과하고_빠진_값이_있으면_실패한다() {
        // when & then
        assertThat(VALIDATOR.validate(RoundPropertiesFixture.명세_기준())).isEmpty();
        assertThat(VALIDATOR.validate(new CollectorRoundProperties(null, Duration.ofMinutes(10),
                Duration.ofSeconds(120)))).isNotEmpty();
    }
}
