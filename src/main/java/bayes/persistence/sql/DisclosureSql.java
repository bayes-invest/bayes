package bayes.persistence.sql;

public final class DisclosureSql {

    public static final String INSERT_IF_ABSENT = """
            INSERT INTO disclosure (
                rcept_no, corp_code, stock_code, corp_name, corp_cls, report_nm, rcept_dt,
                first_seen_at, is_correction, processing_stage, stage_updated_at, retry_count)
            VALUES (
                :rceptNo, :corpCode, :stockCode, :corpName, :corpCls, :reportNm, :rceptDt,
                :firstSeenAt, :correction, :processingStage, :stageUpdatedAt, :retryCount)
            ON CONFLICT (rcept_no) DO NOTHING
            """;

    public static final String SELECT_BY_RCEPT_NO = """
            SELECT
                rcept_no, corp_code, stock_code, corp_name, corp_cls, report_nm, rcept_dt, first_seen_at,
                is_correction, original_rcept_no, type_code, processing_stage, stage_updated_at, retry_count, version
            FROM disclosure
            WHERE rcept_no = :rceptNo
            """;

    public static final String UPDATE_CLASSIFIED = """
            UPDATE disclosure
            SET
                type_code = :typeCode, original_rcept_no = :originalRceptNo, processing_stage = :processingStage,
                stage_updated_at = :stageUpdatedAt, version = version + 1
            WHERE rcept_no = :rceptNo AND version = :version
            """;

    public static final String SELECT_ORIGINAL_RCEPT_NO = """
            SELECT rcept_no
            FROM disclosure
            WHERE corp_code = :corpCode AND type_code = :typeCode AND NOT is_correction AND rcept_no < :beforeRceptNo
            ORDER BY rcept_no DESC
            LIMIT 1
            """;

    public static final String SELECT_TITLES_AFTER = """
            SELECT rcept_no, report_nm
            FROM disclosure
            WHERE rcept_no > :afterRceptNo
            ORDER BY rcept_no
            LIMIT :limit
            """;

    public static final String ASSIGN_TYPE = """
            UPDATE disclosure
            SET type_code = :typeCode
            WHERE rcept_no = :rceptNo AND type_code IS DISTINCT FROM CAST(:typeCode AS varchar)
            """;

    private DisclosureSql() {
    }
}
