package bayes.persistence;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.persistence.sql.DisclosureSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Repository
@RequiredArgsConstructor
public class JdbcDisclosureRepository implements DisclosureRepository {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public boolean insertIfAbsent(Disclosure disclosure) {
        return jdbc.update(DisclosureSql.INSERT_IF_ABSENT, parametersOf(disclosure)) == 1;
    }

    private static MapSqlParameterSource parametersOf(Disclosure disclosure) {
        return new MapSqlParameterSource().addValue("rceptNo", disclosure.getRceptNo())
                .addValue("corpCode", disclosure.getCorpCode())
                .addValue("stockCode", disclosure.getStockCode())
                .addValue("corpName", disclosure.getCorpName())
                .addValue("corpCls", disclosure.getCorpCls())
                .addValue("reportNm", disclosure.getReportNm())
                .addValue("rceptDt", disclosure.getRceptDt())
                .addValue("firstSeenAt", timestamptz(disclosure.getFirstSeenAt()))
                .addValue("correction", disclosure.isCorrection())
                .addValue("processingStage", disclosure.getProcessingStage().name())
                .addValue("stageUpdatedAt", timestamptz(disclosure.getStageUpdatedAt()))
                .addValue("retryCount", disclosure.getRetryCount());
    }

    private static OffsetDateTime timestamptz(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
