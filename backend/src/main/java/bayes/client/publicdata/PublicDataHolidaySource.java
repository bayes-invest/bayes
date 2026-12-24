package bayes.client.publicdata;

import bayes.client.publicdata.dto.PublicDataResponse;
import bayes.domain.calendar.Holiday;
import bayes.domain.calendar.port.HolidaySource;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;

/** 한국천문연구원 특일 정보의 공휴일 (REQ-DATA-16). */
@RequiredArgsConstructor
public class PublicDataHolidaySource implements HolidaySource {

    private static final String REST_DAY_PATH = "/B090041/openapi/service/SpcdeInfoService/getRestDeInfo";

    private static final String PARAM_RESULT_TYPE = "_type";

    private static final String PARAM_YEAR = "solYear";

    private static final String JSON = "json";

    private static final String HOLIDAY = "Y";

    private static final int ROWS = 100;

    private static final String DETAIL_NO_HOLIDAY = "no holiday";

    private static final String DETAIL_ROW = "holiday row";

    private static final ParameterizedTypeReference<PublicDataResponse<PublicDataResponse.RestDay>> REST_DAY = new ParameterizedTypeReference<>() {
    };

    private final PublicDataCaller caller;

    @Override
    public List<Holiday> fetch(int year) {
        List<Holiday> holidays = caller
                .call(REST_DAY_PATH, ROWS, Map.of(PARAM_RESULT_TYPE, JSON, PARAM_YEAR, String.valueOf(year)), REST_DAY)
                .stream()
                .filter(row -> row != null && HOLIDAY.equals(row.isHoliday()))
                .map(row -> toHoliday(row, year))
                .distinct()
                .toList();
        if (holidays.isEmpty()) {
            throw PublicDataCaller.failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_NO_HOLIDAY);
        }
        return holidays;
    }

    private static Holiday toHoliday(PublicDataResponse.RestDay row, int year) {
        if (row.locdate() == null || row.dateName() == null || row.dateName().isBlank()) {
            throw PublicDataCaller.failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_ROW);
        }
        try {
            LocalDate date = LocalDate.parse(row.locdate().toString(), DateTimeFormatter.BASIC_ISO_DATE);
            if (date.getYear() == year) {
                return new Holiday(date, row.dateName().strip());
            }
        } catch (DateTimeException e) {
            // 아래에서 형식 오류로 올린다
        }
        throw PublicDataCaller.failure(EXTERNAL_BAD_RESPONSE, false, null, DETAIL_ROW);
    }
}
