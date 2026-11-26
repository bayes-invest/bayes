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
class DailyPriceJobParametersValidatorTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private static DailyPriceJobParametersValidator 검증기(String instant) {
        return new DailyPriceJobParametersValidator(Clock.fixed(Instant.parse(instant), KST));
    }

    private static JobParameters 파라미터(String date) {
        return new JobParametersBuilder().addString("date", date).toJobParameters();
    }

    @Nested
    @DisplayName("KST 자정 직후(2026-11-26 00:00)면")
    class JustAfterMidnight {

        private final DailyPriceJobParametersValidator validator = 검증기("2026-11-25T15:00:00Z");

        @Test
        void 어제_2026_11_25는_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2026-11-25"))).doesNotThrowAnyException();
        }

        @Test
        void 오늘_2026_11_26은_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-26")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }

    @Nested
    @DisplayName("KST 자정 직전(2026-11-25 23:59:59)이면")
    class JustBeforeMidnight {

        private final DailyPriceJobParametersValidator validator = 검증기("2026-11-25T14:59:59Z");

        @Test
        void 어제_2026_11_24는_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2026-11-24"))).doesNotThrowAnyException();
        }

        @Test
        void 오늘_2026_11_25는_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2026-11-25")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }

    @Nested
    @DisplayName("파라미터가 없거나 형식이 틀리면")
    class Malformed {

        private final DailyPriceJobParametersValidator validator = 검증기("2026-11-26T03:00:00Z");

        @Test
        void 없으면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(new JobParameters()))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("date");
        }

        @ParameterizedTest
        @ValueSource(strings = {"20261125", "2026/11/25", "2026-02-30", " "})
        void 날짜_형식이_틀리면_거절한다(String date) {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터(date)))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }
}
