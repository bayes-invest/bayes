package bayes.persistence;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.stats.Cars;
import bayes.domain.stats.EventCandidate;
import bayes.domain.stats.EventDayRow;
import bayes.domain.stats.EventReturn;
import bayes.domain.stats.EventTarget;
import bayes.domain.stats.PriceChanges;
import bayes.domain.stats.port.EventReturnRepository;
import bayes.persistence.sql.StatsSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class JdbcEventReturnRepository implements EventReturnRepository {

    private static final String BEFORE_FIRST = "";

    private final NamedParameterJdbcTemplate jdbc;

    /** OTHER를 뺀 MVP 유형 (REQ-CLS-02). */
    static List<String> mvpTypes() {
        return Arrays.stream(DisclosureTypeCode.values())
                .filter(type -> type != DisclosureTypeCode.OTHER)
                .map(Enum::name)
                .toList();
    }

    @Override
    public List<EventDayRow> findEventDaysAfter(String afterRceptNo, LocalDate recentFrom, boolean all, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("afterRceptNo", afterRceptNo == null ? BEFORE_FIRST : afterRceptNo)
                .addValue("recentFrom", recentFrom)
                .addValue("all", all)
                .addValue("limit", limit);
        return jdbc.query(StatsSql.SELECT_EVENT_DAYS_AFTER, params,
                (rs, rowNum) -> new EventDayRow(rs.getString("rcept_no"), instant(rs, "first_seen_at"),
                        rs.getObject("rcept_dt", LocalDate.class), rs.getObject("d0", LocalDate.class)));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    @Override
    public int assignEventDays(Map<String, LocalDate> rceptNoToD0) {
        if (rceptNoToD0.isEmpty()) {
            return 0;
        }
        SqlParameterSource[] batch = rceptNoToD0.entrySet()
                .stream()
                .map(entry -> new MapSqlParameterSource().addValue("rceptNo", entry.getKey())
                        .addValue("d0", entry.getValue()))
                .toArray(SqlParameterSource[]::new);
        return Arrays.stream(jdbc.batchUpdate(StatsSql.ASSIGN_EVENT_DAY, batch)).sum();
    }

    @Override
    public List<EventTarget> findTargetsAfter(
            String afterStockCode,
            String afterRceptNo,
            LocalDate baseDate,
            boolean recompute,
            int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("afterStockCode", afterStockCode == null ? BEFORE_FIRST : afterStockCode)
                .addValue("afterRceptNo", afterRceptNo == null ? BEFORE_FIRST : afterRceptNo)
                .addValue("baseDate", baseDate)
                .addValue("recompute", recompute)
                .addValue("types", mvpTypes())
                .addValue("limit", limit);
        return jdbc.query(StatsSql.SELECT_TARGETS_AFTER, params,
                (rs, rowNum) -> new EventTarget(rs.getString("rcept_no"), rs.getString("stock_code"),
                        DisclosureTypeCode.valueOf(rs.getString("type_code")),
                        rs.getObject("d0", LocalDate.class)));
    }

    @Override
    public Map<String, List<EventCandidate>> findCandidates(Collection<String> stockCodes, LocalDate baseDate) {
        Map<String, List<EventCandidate>> stockCodeToCandidates = new LinkedHashMap<>();
        if (stockCodes.isEmpty()) {
            return stockCodeToCandidates;
        }
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("stockCodes", stockCodes)
                .addValue("baseDate", baseDate);
        jdbc.query(StatsSql.SELECT_CANDIDATES, params, rs -> {
            EventCandidate candidate = new EventCandidate(rs.getString("rcept_no"),
                    DisclosureTypeCode.valueOf(rs.getString("type_code")), rs.getObject("d0", LocalDate.class),
                    rs.getBoolean("is_correction"), rs.getBoolean("is_important"));
            stockCodeToCandidates.computeIfAbsent(rs.getString("stock_code"), key -> new ArrayList<>())
                    .add(candidate);
        });
        return stockCodeToCandidates;
    }

    @Override
    public void upsertAll(Map<String, EventReturn> rceptNoToResult) {
        if (rceptNoToResult.isEmpty()) {
            return;
        }
        SqlParameterSource[] batch = rceptNoToResult.entrySet()
                .stream()
                .map(entry -> parametersOf(entry.getKey(), entry.getValue()))
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate(StatsSql.UPSERT_EVENT_RETURN, batch);
    }

    private static SqlParameterSource parametersOf(String rceptNo, EventReturn result) {
        Cars car = result.car();
        Cars prev = result.carFromPrev();
        PriceChanges change = result.change();
        return new MapSqlParameterSource().addValue("rceptNo", rceptNo)
                .addValue("d0", result.d0())
                .addValue("market", result.market() == null ? null : result.market().name(), Types.VARCHAR)
                .addValue("model", result.model() == null ? null : result.model().name(), Types.VARCHAR)
                .addValue("car00", car.win0(), Types.DOUBLE)
                .addValue("car01", car.win1(), Types.DOUBLE)
                .addValue("car05", car.win5(), Types.DOUBLE)
                .addValue("car020", car.win20(), Types.DOUBLE)
                .addValue("carM10", prev.win0(), Types.DOUBLE)
                .addValue("carM11", prev.win1(), Types.DOUBLE)
                .addValue("carM15", prev.win5(), Types.DOUBLE)
                .addValue("carM120", prev.win20(), Types.DOUBLE)
                .addValue("ret00", change.win0(), Types.DOUBLE)
                .addValue("ret01", change.win1(), Types.DOUBLE)
                .addValue("ret05", change.win5(), Types.DOUBLE)
                .addValue("ret020", change.win20(), Types.DOUBLE)
                .addValue("excludedReason", result.excludedReason() == null ? null : result.excludedReason().name(),
                        Types.VARCHAR)
                .addValue("complete", result.complete());
    }
}
