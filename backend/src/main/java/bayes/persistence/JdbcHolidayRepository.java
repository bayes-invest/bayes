package bayes.persistence;

import bayes.domain.calendar.Holiday;
import bayes.domain.calendar.port.HolidayRepository;
import bayes.persistence.sql.HolidaySql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.stream.IntStream;

@Repository
@RequiredArgsConstructor
public class JdbcHolidayRepository implements HolidayRepository {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    @Transactional
    public void replaceYear(int year, List<Holiday> holidays) {
        Year target = Year.of(year);
        jdbc.update(HolidaySql.DELETE_BETWEEN, between(target.atDay(1), target.atDay(target.length())));
        jdbc.batchUpdate(HolidaySql.INSERT, IntStream.range(0, holidays.size())
                .mapToObj(seq -> parametersOf(holidays.get(seq), seq))
                .toArray(SqlParameterSource[]::new));
    }

    private static SqlParameterSource between(LocalDate from, LocalDate to) {
        return new MapSqlParameterSource().addValue("from", from).addValue("to", to);
    }

    private static SqlParameterSource parametersOf(Holiday holiday, int seq) {
        return new MapSqlParameterSource().addValue("date", holiday.date())
                .addValue("seq", seq)
                .addValue("name", holiday.name());
    }

    @Override
    public List<Holiday> findBetween(LocalDate from, LocalDate to) {
        return jdbc.query(HolidaySql.SELECT_BETWEEN, between(from, to), (row, rowNum) -> new Holiday(
                row.getObject("holiday_date", LocalDate.class), row.getString("name")));
    }
}
