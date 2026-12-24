package bayes.app.batch.price;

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

@Tag("REQ-STAT-30")
@Tag("REQ-STAT-34")
class PriceBackfillJobParametersValidatorTest {

    // 오늘 2026-11-26(KST) 12:00
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T03:00:00Z"), ZoneId.of("Asia/Seoul"));

    private final PriceBackfillJobParametersValidator validator = new PriceBackfillJobParametersValidator(clock);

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
    void 계획한_백필_기간이면_통과한다() {
        // when & then
        assertThatCode(() -> validator.validate(파라미터("2020-10-01", "2026-11-25"))).doesNotThrowAnyException();
    }

    @Test
    void 시작과_끝이_같은_하루도_통과한다() {
        // when & then
        assertThatCode(() -> validator.validate(파라미터("2026-11-25", "2026-11-25"))).doesNotThrowAnyException();
    }

    @Test
    void from이_to보다_하루_뒤면_거절한다() {
        // when & then
        assertThatThrownBy(() -> validator.validate(파라미터("2026-11-25", "2026-11-24")))
                .isInstanceOf(InvalidJobParametersException.class);
    }

    @Nested
    @DisplayName("파라미터가 없거나 형식이 틀리면")
    class Malformed {

        @Test
        void 하나도_없으면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(new JobParameters()))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("from");
        }

        @Test
        void to가_없으면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2020-10-01", null)))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("to");
        }

        @ParameterizedTest
        @ValueSource(strings = {"20201001", "2020/10/01", "2021-02-30", " "})
        void 날짜_형식이_틀리면_거절한다(String from) {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터(from, "2026-11-25")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }

    @Nested
    @DisplayName("from이 가격 출처의 제공 시작일(2020-01-02) 근처면")
    @Tag("REQ-DATA-14")
    class SourceStart {

        @Test
        void 제공_시작일이면_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2020-01-02", "2026-11-25"))).doesNotThrowAnyException();
        }

        @Test
        void 제공_시작일_하루_전이면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2020-01-01", "2026-11-25")))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("2020-01-02");
        }
    }

    @Nested
    @DisplayName("to가 오늘(KST) 근처면")
    class Today {

        @Test
        void 어제면_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2026-11-01", "2026-11-25"))).doesNotThrowAnyException();
        }

        @Test
        void 오늘이면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-01", "2026-11-26")))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("2026-11-25");
        }

        @Test
        void 미래면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-01", "9999-12-31")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }
}
