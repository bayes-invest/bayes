package bayes.app.batch.price;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.time.Clock;
import java.time.LocalDate;

/**
 * 가격 백필 기간(from, to)을 잡 시작 전에 검사한다. 오늘 날짜는 입력을 거절하는 데만 쓰고, 적재 기간은 파라미터로만 정한다 (REQ-STAT-30).
 */
@RequiredArgsConstructor
public class PriceBackfillJobParametersValidator implements JobParametersValidator {

    static final String PARAM_FROM = "from";
    static final String PARAM_TO = "to";

    // KRX 유가, 코스닥 일별매매정보와 지수의 제공 시작일 (REQ-PRE-06, REQ-DATA-07)
    static final LocalDate SOURCE_START = LocalDate.of(2010, 1, 4);

    private final Clock clock;

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        LocalDate from = JobParameterDates.required(parameters, PARAM_FROM);
        LocalDate to = JobParameterDates.required(parameters, PARAM_TO);

        if (from.isAfter(to)) {
            throw new InvalidJobParametersException("가격 백필 from이 to보다 뒤일 수 없다 (from=" + from + ", to=" + to + ")");
        }
        if (from.isBefore(SOURCE_START)) {
            throw new InvalidJobParametersException(
                    "가격 백필 from은 KRX 제공 시작일 " + SOURCE_START + " 이후다 (from=" + from + ")");
        }
        // 당일분은 그날 밤까지 제공되지 않는다 (REQ-STAT-26)
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        if (to.isAfter(yesterday)) {
            throw new InvalidJobParametersException("가격 백필 to는 어제 " + yesterday + "까지다 (to=" + to + ")");
        }
    }
}
