package bayes.app.batch.partition;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.time.Clock;
import java.time.Year;
import java.util.regex.Pattern;

/** 파티션을 만들 연도(year)를 검사한다. 지난 연도는 DEFAULT 파티션에 행이 있을 수 있어 받지 않는다 (REQ-DB-11). */
@RequiredArgsConstructor
public class PartitionJobParametersValidator implements JobParametersValidator {

    static final String PARAM_YEAR = "year";

    private static final Pattern YEAR_FORMAT = Pattern.compile("[0-9]{4}");

    private final Clock clock;

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        String value = parameters == null ? null : parameters.getString(PARAM_YEAR);
        if (value == null || value.isBlank()) {
            throw new InvalidJobParametersException("파라미터 year가 없다 (예: year=2027)");
        }
        if (!YEAR_FORMAT.matcher(value).matches()) {
            throw new InvalidJobParametersException("파라미터 year는 네 자리 연도다");
        }
        int year = Integer.parseInt(value);
        int thisYear = Year.now(clock).getValue();
        if (year < thisYear) {
            throw new InvalidJobParametersException("year는 올해 " + thisYear + " 이후다 (year=" + year + ")");
        }
    }

    static int yearOf(JobParameters parameters) {
        return Integer.parseInt(parameters.getString(PARAM_YEAR));
    }
}
