package bayes.app.batch.partition;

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

@Tag("REQ-DB-11")
class PartitionJobParametersValidatorTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private static PartitionJobParametersValidator 검증기(String instant) {
        return new PartitionJobParametersValidator(Clock.fixed(Instant.parse(instant), KST));
    }

    private static JobParameters 파라미터(String year) {
        return new JobParametersBuilder().addString("year", year).toJobParameters();
    }

    @Nested
    @DisplayName("12월(2026-12-01 KST)에 실행하면")
    class InDecember {

        private final PartitionJobParametersValidator validator = 검증기("2026-12-01T00:00:00Z");

        @Test
        void 다음_해_2027은_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2027"))).doesNotThrowAnyException();
        }

        @Test
        void 올해_2026도_통과한다() {
            // when & then
            assertThatCode(() -> validator.validate(파라미터("2026"))).doesNotThrowAnyException();
        }

        @Test
        void 작년_2025는_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터("2025")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }

    @Nested
    @DisplayName("KST 해가 바뀌는 경계면")
    class YearBoundary {

        @Test
        void KST_2026년_12월_31일_23시59분59초에는_2026이_올해라_통과한다() {
            // when & then
            assertThatCode(() -> 검증기("2026-12-31T14:59:59Z").validate(파라미터("2026")))
                    .doesNotThrowAnyException();
        }

        @Test
        void KST_2027년_1월_1일_0시에는_2026이_작년이라_거절한다() {
            // when & then
            assertThatThrownBy(() -> 검증기("2026-12-31T15:00:00Z").validate(파라미터("2026")))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }

    @Nested
    @DisplayName("파라미터가 없거나 형식이 틀리면")
    class Malformed {

        private final PartitionJobParametersValidator validator = 검증기("2026-12-01T00:00:00Z");

        @Test
        void 없으면_거절한다() {
            // when & then
            assertThatThrownBy(() -> validator.validate(new JobParameters()))
                    .isInstanceOf(InvalidJobParametersException.class)
                    .hasMessageContaining("year");
        }

        @ParameterizedTest
        @ValueSource(strings = {"abc", "27", "2027-01", " "})
        void 네_자리_연도가_아니면_거절한다(String year) {
            // when & then
            assertThatThrownBy(() -> validator.validate(파라미터(year)))
                    .isInstanceOf(InvalidJobParametersException.class);
        }
    }
}
