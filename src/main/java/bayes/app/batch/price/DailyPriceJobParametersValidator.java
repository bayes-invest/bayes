package bayes.app.batch.price;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.time.Clock;
import java.time.LocalDate;

/** 기준일(date)을 잡 시작 전에 검사한다. 당일분은 아직 제공되지 않으므로 어제까지만 받는다 (REQ-STAT-26, REQ-STAT-30). */
@RequiredArgsConstructor
public class DailyPriceJobParametersValidator implements JobParametersValidator {

    static final String PARAM_DATE = "date";

    private final Clock clock;

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        LocalDate date = JobParameterDates.required(parameters, PARAM_DATE);
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        if (date.isAfter(yesterday)) {
            throw new InvalidJobParametersException("기준일 date는 어제 " + yesterday + "까지다 (date=" + date + ")");
        }
    }
}
