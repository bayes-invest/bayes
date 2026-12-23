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

    // 공공데이터포털 주식시세정보, 지수시세정보의 제공 시작일 (REQ-DATA-14)
    static final LocalDate SOURCE_START = LocalDate.of(2020, 1, 2);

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
                    "가격 백필 from은 가격 출처의 제공 시작일 " + SOURCE_START + " 이후다 (from=" + from + ")");
        }
        // 기준일 자료는 다음 영업일 13시 이후에 올라온다. 어제분도 그 전에는 비어 있다 (REQ-STAT-26)
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        if (to.isAfter(yesterday)) {
            throw new InvalidJobParametersException("가격 백필 to는 어제 " + yesterday + "까지다 (to=" + to + ")");
        }
    }
}
