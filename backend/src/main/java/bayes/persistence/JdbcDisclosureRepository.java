package bayes.persistence;

import bayes.domain.disclosure.Confidence;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosureDetail;
import bayes.domain.disclosure.DisclosureListItem;
import bayes.domain.disclosure.DisclosureState;
import bayes.domain.disclosure.DisclosureSubType;
import bayes.domain.disclosure.DisclosureTitle;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ProcessingStage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureClassificationRepository;
import bayes.domain.disclosure.port.DisclosureDetailBackfillRepository;
import bayes.domain.disclosure.port.DisclosureDetailQuery;
import bayes.domain.disclosure.port.DisclosureListQuery;
import bayes.domain.disclosure.port.DisclosureRecoveryRepository;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureTypeAssignmentRepository;
import bayes.persistence.sql.DisclosureSql;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class JdbcDisclosureRepository
        implements
            DisclosureRepository,
            DisclosureClassificationRepository,
            DisclosureRecoveryRepository,
            DisclosureTypeAssignmentRepository,
            DisclosureDetailBackfillRepository,
            DisclosureListQuery,
            DisclosureDetailQuery {

    private static final String BEFORE_FIRST_RCEPT_NO = "";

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

    @Override
    public Optional<Disclosure> findByRceptNo(String rceptNo) {
        return jdbc.query(DisclosureSql.SELECT_BY_RCEPT_NO, new MapSqlParameterSource("rceptNo", rceptNo),
                (rs, rowNum) -> restore(rs)).stream().findFirst();
    }

    private static Disclosure restore(ResultSet rs) throws SQLException {
        RawDisclosure row = new RawDisclosure(rs.getString("rcept_no"), rs.getString("corp_code"),
                rs.getString("corp_name"), rs.getString("stock_code"), rs.getString("corp_cls"),
                rs.getString("report_nm"), null, rs.getObject("rcept_dt", LocalDate.class), null);
        DisclosureTypeCode typeCode = enumOf(DisclosureTypeCode.class, rs.getString("type_code"));
        DisclosureDetail detail = new DisclosureDetail(enumOf(DisclosureSubType.class, rs.getString("sub_type")),
                enumOf(Confidence.class, rs.getString("confidence")),
                DisclosureFactsJson.read(typeCode, rs.getString("facts")));
        DisclosureState state = new DisclosureState(instant(rs, "first_seen_at"), rs.getBoolean("is_correction"),
                rs.getString("original_rcept_no"), typeCode, detail,
                ProcessingStage.valueOf(rs.getString("processing_stage")), instant(rs, "stage_updated_at"),
                rs.getInt("retry_count"), rs.getLong("version"));
        return Disclosure.restore(row, state);
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String name) {
        return name == null ? null : Enum.valueOf(type, name);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    @Override
    public boolean updateType(Disclosure disclosure) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("rceptNo", disclosure.getRceptNo())
                .addValue("typeCode", disclosure.getTypeCode().name())
                .addValue("version", disclosure.getVersion());
        return jdbc.update(DisclosureSql.UPDATE_TYPE, params) == 1;
    }

    @Override
    public boolean updateClassified(Disclosure disclosure) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("rceptNo", disclosure.getRceptNo())
                .addValue("typeCode", disclosure.getTypeCode().name())
                .addValue("originalRceptNo", disclosure.getOriginalRceptNo())
                .addValue("subType", nameOf(disclosure.getSubType()))
                .addValue("confidence", nameOf(disclosure.getConfidence()))
                .addValue("facts", DisclosureFactsJson.write(disclosure.getFacts()))
                .addValue("processingStage", disclosure.getProcessingStage().name())
                .addValue("stageUpdatedAt", timestamptz(disclosure.getStageUpdatedAt()))
                .addValue("version", disclosure.getVersion());
        return jdbc.update(DisclosureSql.UPDATE_CLASSIFIED, params) == 1;
    }

    private static String nameOf(Enum<?> value) {
        return value == null ? null : value.name();
    }

    @Override
    public List<Disclosure> findStuck(ProcessingStage stage, Instant updatedBefore, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("processingStage", stage.name())
                .addValue("updatedBefore", timestamptz(updatedBefore))
                .addValue("limit", limit);
        return jdbc.query(DisclosureSql.SELECT_STUCK, params, (rs, rowNum) -> restore(rs));
    }

    @Override
    public boolean updateStage(Disclosure disclosure) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("rceptNo", disclosure.getRceptNo())
                .addValue("processingStage", disclosure.getProcessingStage().name())
                .addValue("stageUpdatedAt", timestamptz(disclosure.getStageUpdatedAt()))
                .addValue("retryCount", disclosure.getRetryCount())
                .addValue("version", disclosure.getVersion());
        return jdbc.update(DisclosureSql.UPDATE_STAGE, params) == 1;
    }

    @Override
    public Optional<String> findOriginalRceptNo(String corpCode, DisclosureTypeCode type, String beforeRceptNo) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("corpCode", corpCode)
                .addValue("typeCode", type.name())
                .addValue("beforeRceptNo", beforeRceptNo);
        return jdbc.queryForList(DisclosureSql.SELECT_ORIGINAL_RCEPT_NO, params, String.class).stream().findFirst();
    }

    @Override
    public List<DisclosureTitle> findTitlesAfter(String afterRceptNo, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("afterRceptNo", afterRceptNo == null ? BEFORE_FIRST_RCEPT_NO : afterRceptNo)
                .addValue("limit", limit);
        return jdbc.query(DisclosureSql.SELECT_TITLES_AFTER, params,
                (rs, rowNum) -> new DisclosureTitle(rs.getString("rcept_no"), rs.getString("report_nm")));
    }

    @Override
    public int assignTypes(Map<String, DisclosureTypeCode> rceptNoToType) {
        if (rceptNoToType.isEmpty()) {
            return 0;
        }
        SqlParameterSource[] batch = rceptNoToType.entrySet()
                .stream()
                .map(entry -> new MapSqlParameterSource().addValue("rceptNo", entry.getKey())
                        .addValue("typeCode", entry.getValue().name()))
                .toArray(SqlParameterSource[]::new);
        return Arrays.stream(jdbc.batchUpdate(DisclosureSql.ASSIGN_TYPE, batch)).sum();
    }

    @Override
    public List<Disclosure> findWithoutDetail(Set<DisclosureTypeCode> types, String afterRceptNo, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("types", namesOf(types))
                .addValue("afterRceptNo", afterRceptNo == null ? BEFORE_FIRST_RCEPT_NO : afterRceptNo)
                .addValue("limit", limit);
        return jdbc.query(DisclosureSql.SELECT_WITHOUT_DETAIL_AFTER, params, (rs, rowNum) -> restore(rs));
    }

    private static List<String> namesOf(Set<DisclosureTypeCode> types) {
        return types.stream().map(Enum::name).toList();
    }

    @Override
    public int countWithoutDetail(Set<DisclosureTypeCode> types) {
        return jdbc.queryForObject(DisclosureSql.COUNT_WITHOUT_DETAIL,
                new MapSqlParameterSource("types", namesOf(types)), Integer.class);
    }

    @Override
    public boolean updateDetail(Disclosure disclosure) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("rceptNo", disclosure.getRceptNo())
                .addValue("typeCode", disclosure.getTypeCode().name())
                .addValue("subType", nameOf(disclosure.getSubType()))
                .addValue("confidence", nameOf(disclosure.getConfidence()))
                .addValue("facts", DisclosureFactsJson.write(disclosure.getFacts()))
                .addValue("version", disclosure.getVersion());
        return jdbc.update(DisclosureSql.UPDATE_DETAIL, params) == 1;
    }

    @Override
    public List<DisclosureListItem> findByDate(LocalDate date, boolean importantOnly) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("date", date)
                .addValue("importantOnly", importantOnly);
        return jdbc.query(DisclosureSql.SELECT_LIST_BY_DATE, params,
                (rs, rowNum) -> new DisclosureListItem(rs.getString("rcept_no"), rs.getString("corp_name"),
                        rs.getString("corp_cls"), rs.getString("label_ko"), rs.getBoolean("is_correction"),
                        instant(rs, "first_seen_at")));
    }
}
