package bayes.app.batch.stats;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** 통계 잡 파라미터. date(기준일)는 어제까지, recompute=true면 끝난 사건도 다시 계산한다 (REQ-STAT-30). */
public final class StatsJobParameters {

    public static final String PARAM_DATE = "date";
    public static final String PARAM_RECOMPUTE = "recompute";

    private StatsJobParameters() {
    }

    static LocalDate baseDate(JobParameters parameters) {
        return LocalDate.parse(parameters.getString(PARAM_DATE));
    }

    static boolean recompute(JobParameters parameters) {
        return Boolean.parseBoolean(parameters.getString(PARAM_RECOMPUTE));
    }

    static JobParametersValidator validator(Clock clock) {
        return parameters -> {
            String value = parameters == null ? null : parameters.getString(PARAM_DATE);
            if (value == null || value.isBlank()) {
                throw new InvalidJobParametersException("파라미터 date가 없다 (예: date=2026-11-25)");
            }
            LocalDate date;
            try {
                date = LocalDate.parse(value);
            } catch (DateTimeParseException e) {
                throw new InvalidJobParametersException("파라미터 date는 yyyy-MM-dd 형식이다");
            }
            LocalDate yesterday = LocalDate.now(clock).minusDays(1);
            if (date.isAfter(yesterday)) {
                throw new InvalidJobParametersException("기준일 date는 어제 " + yesterday + "까지다 (date=" + date + ")");
            }
        };
    }
}
