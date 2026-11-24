package bayes.app.batch.backfill;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("REQ-COL-29")
class BackfillJobParametersValidatorTest {

    // 오늘 2026-11-25(KST). 실시간 수집이 끝난 날은 2026-11-23
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-25T03:00:00Z"), ZoneId.of("Asia/Seoul"));

    private final BackfillJobParametersValidator validator = new BackfillJobParametersValidator(clock);

    private static JobParameters 파라미터(String from, String to) {
        JobParametersBuilder builder = new JobParametersBuilder();
        if (from != null) {
            builder.addString("from", from);
        }
        if (to != null) {
            builder.addString("to", to);
        }
        return builder.toJobParameters();
    }

    @Test
    void 기간이_맞으면_통과한다() {
        // when & then
        assertThatCode(() -> validator.validate(파라미터("2021-11-24", "2026-11-23"))).doesNotThrowAnyException();
    }

    @Test
    void 시작과_끝이_같은_하루도_통과한다() {
        // when & then
        assertThatCode(() -> validator.validate(파라미터("2026-11-23", "2026-11-23"))).doesNotThrowAnyException();
    }

    @Test
    void 파라미터가_하나도_없으면_거절한다() {
        // when & then
        assertThatThrownBy(() -> validator.validate(new JobParameters()))
                .isInstanceOf(InvalidJobParametersException.class)
                .hasMessageContaining("from");
    }

    @Test
    void to가_없으면_거절한다() {
        // when & then
        assertThatThrownBy(() -> validator.validate(파라미터("2021-11-24", null)))
                .isInstanceOf(InvalidJobParametersException.class)
                .hasMessageContaining("to");
    }

    @ParameterizedTest
    @ValueSource(strings = {"20211124", "2021/11/24", "2021-02-30", " "})
    void 날짜_형식이_틀리면_거절한다(String from) {
        // when & then
        assertThatThrownBy(() -> validator.validate(파라미터(from, "2026-11-23")))
                .isInstanceOf(InvalidJobParametersException.class);
    }

    @Test
    void from이_to보다_하루_뒤면_거절한다() {
        // when & then
        assertThatThrownBy(() -> validator.validate(파라미터("2026-11-24", "2026-11-23")))
                .isInstanceOf(InvalidJobParametersException.class);
    }

    @Nested
    @DisplayName("to가 실시간 수집이 끝난 날 이후면")
    @Tag("REQ-COL-30")
    class Settled {

        @Test
        void 이틀_전까지는_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2026-11-01", "2026-11-23"))).doesNotThrowAnyException();
        }

        @Test
        void 어제면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-01", "2026-11-24")))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("2026-11-23");
        }

        @Test
        void 오늘이나_미래면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-01", "2026-11-25")))
                    .isInstanceOf(InvalidJobParametersException.class);
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-01", "9999-12-31")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }

    @Nested
    @DisplayName("기간이 길면")
    class MaxSpan {

        @Test
        void 정확히_6년은_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2020-11-23", "2026-11-23"))).doesNotThrowAnyException();
        }

        @Test
        void 기간이_6년보다_하루_길면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2020-11-22", "2026-11-23")))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("6년");
        }

        @Test
        void 아주_먼_과거부터면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("0001-01-01", "2026-11-23")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }
}
