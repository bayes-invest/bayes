package bayes.app.batch.price;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** 잡 파라미터의 yyyy-MM-dd 날짜를 읽는다. 없거나 형식이 틀리면 잡을 시작하지 않고 거절한다. */
public final class JobParameterDates {

    private JobParameterDates() {
    }

    public static LocalDate required(JobParameters parameters, String key) throws InvalidJobParametersException {
        String value = parameters == null ? null : parameters.getString(key);
        if (value == null || value.isBlank()) {
            throw new InvalidJobParametersException("파라미터 " + key + "가 없다 (예: " + key + "=2026-11-25)");
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidJobParametersException("파라미터 " + key + "는 yyyy-MM-dd 형식이다");
        }
    }
}
