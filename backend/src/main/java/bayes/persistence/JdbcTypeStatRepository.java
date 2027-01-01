package bayes.persistence;

import bayes.domain.stats.TypeStatRule;
import bayes.domain.stats.port.TypeStatRepository;
import bayes.persistence.sql.StatsSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Repository
@RequiredArgsConstructor
public class JdbcTypeStatRepository implements TypeStatRepository {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    @Transactional
    public int aggregate(LocalDate baseDate) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("baseDate", baseDate)
                .addValue("types", JdbcEventReturnRepository.mvpTypes())
                .addValue("lower", TypeStatRule.WINSOR_LOWER)
                .addValue("upper", TypeStatRule.WINSOR_UPPER)
                .addValue("binEdges", TypeStatRule.binEdges())
                .addValue("allSubTypes", TypeStatRule.ALL_SUB_TYPES)
                .addValue("minSample", TypeStatRule.MIN_VISIBLE_SAMPLE);
        Integer written = jdbc.queryForObject(StatsSql.AGGREGATE_TYPE_STAT, params, Integer.class);
        return written == null ? 0 : written;
    }
}
