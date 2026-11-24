package bayes.app.batch.backfill;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** 잡을 시작하기 전에 기간 파라미터를 검사한다. 없거나 형식이 틀리면 실행 기록을 만들지 않고 거절한다. */
public class BackfillJobParametersValidator implements JobParametersValidator {

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        LocalDate from = dateOf(parameters, BackfillTasklet.PARAM_FROM);
        LocalDate to = dateOf(parameters, BackfillTasklet.PARAM_TO);
        if (from.isAfter(to)) {
            throw new InvalidJobParametersException("백필 기간은 from이 to보다 뒤일 수 없다 (from=" + from + ", to=" + to + ")");
        }
    }

    private static LocalDate dateOf(JobParameters parameters, String key) throws InvalidJobParametersException {
        String value = parameters == null ? null : parameters.getString(key);
        if (value == null || value.isBlank()) {
            throw new InvalidJobParametersException("백필 파라미터 " + key + "가 없다 (예: " + key + "=2026-11-23)");
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidJobParametersException("백필 파라미터 " + key + "는 yyyy-MM-dd 형식이다");
        }
    }
}
