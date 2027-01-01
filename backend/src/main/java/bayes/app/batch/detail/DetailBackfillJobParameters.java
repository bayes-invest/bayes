package bayes.app.batch.detail;

import bayes.domain.disclosure.DisclosureTypeCode;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

/** types는 채울 유형(+로 잇는다), run은 실행을 구분하는 아무 값. */
public final class DetailBackfillJobParameters {

    public static final String PARAM_TYPES = "types";
    public static final String PARAM_RUN = "run";

    // 쉼표는 Spring Batch가 key=value,파라미터타입 구분자로 쓴다
    private static final Pattern TYPE_SEPARATOR = Pattern.compile("\\+");

    private DetailBackfillJobParameters() {
    }

    static Set<DisclosureTypeCode> types(JobParameters parameters) {
        Set<DisclosureTypeCode> types = EnumSet.noneOf(DisclosureTypeCode.class);
        Arrays.stream(TYPE_SEPARATOR.split(parameters.getString(PARAM_TYPES)))
                .map(DisclosureTypeCode::valueOf)
                .forEach(types::add);
        return types;
    }

    static JobParametersValidator validator() {
        return parameters -> {
            requirePresent(parameters, PARAM_TYPES);
            requirePresent(parameters, PARAM_RUN);
            try {
                Set<DisclosureTypeCode> types = types(parameters);
                if (types.isEmpty() || types.contains(DisclosureTypeCode.OTHER)) {
                    throw new InvalidJobParametersException("파라미터 types에는 채울 상세가 있는 유형만 하나 이상 적는다");
                }
            } catch (IllegalArgumentException e) {
                throw new InvalidJobParametersException("파라미터 types에 모르는 유형이 있다 (예: types=RIGHTS_ISSUE+CB_ISSUE)");
            }
        };
    }

    private static void requirePresent(JobParameters parameters, String name) throws InvalidJobParametersException {
        String value = parameters == null ? null : parameters.getString(name);
        if (value == null || value.isBlank()) {
            throw new InvalidJobParametersException("파라미터 " + name + "가 없다");
        }
    }
}
