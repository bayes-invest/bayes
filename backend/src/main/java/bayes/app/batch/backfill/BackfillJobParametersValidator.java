package bayes.app.batch.backfill;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * 잡을 시작하기 전에 기간 파라미터를 검사한다. 어기면 실행 기록을 만들지 않고 거절한다. 오늘 날짜는 입력을 거절하는 데만 쓰고, 적재할 기간은 파라미터로만 정한다(REQ-STAT-30).
 */
@RequiredArgsConstructor
public class BackfillJobParametersValidator implements JobParametersValidator {

    // 실시간 수집이 끝난 날까지만 백필한다. 전날 목록은 날짜가 바뀐 뒤 실시간 수집이 다시 읽으므로(REQ-COL-33),
    // 어제 이후를 백필이 먼저 넣으면 실시간 수집이 "이미 있음"을 받아 알림 이벤트가 빠진다 (PLAN-39 리뷰 M1)
    private static final int SETTLED_DAYS = 2;

    // 명세 기간 5년에 여유 1년
    private static final int MAX_YEARS = 6;

    private final Clock clock;

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        LocalDate from = dateOf(parameters, BackfillTasklet.PARAM_FROM);
        LocalDate to = dateOf(parameters, BackfillTasklet.PARAM_TO);

        if (from.isAfter(to)) {
            throw new InvalidJobParametersException("백필 기간은 from이 to보다 뒤일 수 없다 (from=" + from + ", to=" + to + ")");
        }
        LocalDate lastSettled = LocalDate.now(clock).minusDays(SETTLED_DAYS);
        if (to.isAfter(lastSettled)) {
            throw new InvalidJobParametersException(
                    "백필 to는 실시간 수집이 끝난 " + lastSettled + "까지다 (to=" + to + ")");
        }
        if (from.isBefore(to.minusYears(MAX_YEARS))) {
            throw new InvalidJobParametersException(
                    "백필 기간은 최대 " + MAX_YEARS + "년이다 (from=" + from + ", to=" + to + ")");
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
