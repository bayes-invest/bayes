package bayes.app.batch.backfill;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("REQ-COL-29")
class BackfillJobParametersValidatorTest {

    private final BackfillJobParametersValidator validator = new BackfillJobParametersValidator();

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
}
