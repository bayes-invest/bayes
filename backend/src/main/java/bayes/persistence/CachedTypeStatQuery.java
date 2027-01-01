package bayes.persistence;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.stats.StatMarket;
import bayes.domain.stats.TypeStat;
import bayes.domain.stats.port.TypeStatQuery;
import bayes.persistence.sql.StatsSql;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Redis가 장애면 DB에서 읽고 캐시 쓰기는 건너뛴다 (PLAN-54 D2). 행이 없는 키도 빈 목록으로 캐시한다.
// 캐시 형식이 앱 전역 Jackson 설정에 따라 바뀌지 않게 자체 JsonMapper를 쓴다
@Slf4j
@Repository
@RequiredArgsConstructor
public class CachedTypeStatQuery implements TypeStatQuery {

    static final String KEY_PREFIX = "stat:v2:";
    private static final String KEY_SEPARATOR = ":";
    private static final Duration TTL = Duration.ofHours(24);
    private static final TypeReference<List<TypeStat>> ROWS = new TypeReference<>() {
    };
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final NamedParameterJdbcTemplate jdbc;
    private final StringRedisTemplate redis;

    @Override
    public List<TypeStat> find(DisclosureTypeCode type, String subType, StatMarket market) {
        String key = keyOf(type, subType, market);
        String cached;
        try {
            cached = redis.opsForValue().get(key);
        } catch (DataAccessException e) {
            log.warn("type stat cache unavailable, reading db cause={}", e.getClass().getSimpleName());
            return readDb(type, subType, market);
        }

        Optional<List<TypeStat>> hit = parse(key, cached);
        if (hit.isPresent()) {
            return hit.get();
        }

        List<TypeStat> rows = readDb(type, subType, market);
        writeCache(key, rows);
        return rows;
    }

    static String keyOf(DisclosureTypeCode type, String subType, StatMarket market) {
        return KEY_PREFIX + type.name() + KEY_SEPARATOR + subType + KEY_SEPARATOR + market.name();
    }

    private List<TypeStat> readDb(DisclosureTypeCode type, String subType, StatMarket market) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("typeCode", type.name())
                .addValue("subType", subType)
                .addValue("market", market.name());
        return jdbc.query(StatsSql.SELECT_TYPE_STAT, params,
                (rs, rowNum) -> new TypeStat(DisclosureTypeCode.valueOf(rs.getString("type_code")),
                        rs.getString("sub_type"), StatMarket.valueOf(rs.getString("market")), rs.getInt("win"),
                        rs.getDouble("mean_car"), rs.getDouble("median_car"), rs.getDouble("win_rate"),
                        rs.getObject("std_car", Double.class), rs.getObject("t_stat", Double.class),
                        rs.getDouble("mean_ret"), rs.getDouble("median_ret"), rs.getDouble("ret_win_rate"),
                        bins(rs, "car_bins"), bins(rs, "ret_bins"), rs.getInt("sample_n"),
                        rs.getObject("period_from", LocalDate.class),
                        rs.getObject("period_to", LocalDate.class), rs.getBoolean("visible")));
    }

    private static List<Integer> bins(ResultSet rs, String column) throws SQLException {
        return List.of((Integer[]) rs.getArray(column).getArray());
    }

    private Optional<List<TypeStat>> parse(String key, String cached) {
        if (cached == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(JSON.readValue(cached, ROWS));
        } catch (JacksonException e) {
            log.warn("type stat cache unreadable, reading db key={} cause={}", key, e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private void writeCache(String key, List<TypeStat> rows) {
        try {
            redis.opsForValue().set(key, JSON.writeValueAsString(rows), TTL);
        } catch (DataAccessException e) {
            log.warn("type stat cache unavailable, skipped caching cause={}", e.getClass().getSimpleName());
        }
    }
}
