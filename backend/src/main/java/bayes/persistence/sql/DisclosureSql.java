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
                is_correction, original_rcept_no, type_code, sub_type, confidence, facts, processing_stage,
                stage_updated_at, retry_count, version
            FROM disclosure
            WHERE rcept_no = :rceptNo
            """;

    public static final String UPDATE_CLASSIFIED = """
            UPDATE disclosure
            SET
                type_code = :typeCode, original_rcept_no = :originalRceptNo, sub_type = :subType,
                confidence = :confidence, facts = CAST(:facts AS jsonb), processing_stage = :processingStage,
                stage_updated_at = :stageUpdatedAt, version = version + 1
            WHERE rcept_no = :rceptNo AND version = :version
            """;

    public static final String UPDATE_TYPE = """
            UPDATE disclosure
            SET type_code = :typeCode, version = version + 1
            WHERE rcept_no = :rceptNo AND version = :version
            """;

    public static final String SELECT_STUCK = """
            SELECT
                rcept_no, corp_code, stock_code, corp_name, corp_cls, report_nm, rcept_dt, first_seen_at,
                is_correction, original_rcept_no, type_code, sub_type, confidence, facts, processing_stage,
                stage_updated_at, retry_count, version
            FROM disclosure
            WHERE processing_stage = :processingStage AND stage_updated_at < :updatedBefore
            ORDER BY stage_updated_at, rcept_no
            LIMIT :limit
            """;

    public static final String UPDATE_STAGE = """
            UPDATE disclosure
            SET
                processing_stage = :processingStage, stage_updated_at = :stageUpdatedAt, retry_count = :retryCount,
                version = version + 1
            WHERE rcept_no = :rceptNo AND version = :version
            """;

    public static final String SELECT_MARKET_CAP_BASIS = """
            SELECT p.trade_date, p.close, m.listed_shares
            FROM daily_price p
            LEFT JOIN stock_master m ON m.stock_code = p.stock_code
            WHERE p.stock_code = :stockCode AND p.trade_date < :date
            ORDER BY p.trade_date DESC
            LIMIT 1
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

    // 유형이 바뀌면 이전 유형으로 읽은 상세는 맞지 않는다
    public static final String ASSIGN_TYPE = """
            UPDATE disclosure
            SET type_code = :typeCode, sub_type = NULL, confidence = NULL, facts = NULL
            WHERE rcept_no = :rceptNo AND type_code IS DISTINCT FROM CAST(:typeCode AS varchar)
            """;

    public static final String SELECT_WITHOUT_DETAIL_AFTER = """
            SELECT
                rcept_no, corp_code, stock_code, corp_name, corp_cls, report_nm, rcept_dt, first_seen_at,
                is_correction, original_rcept_no, type_code, sub_type, confidence, facts, processing_stage,
                stage_updated_at, retry_count, version
            FROM disclosure
            WHERE processing_stage = 'BACKFILLED' AND NOT is_correction AND confidence IS NULL
                AND type_code IN (:types) AND rcept_no > :afterRceptNo
            ORDER BY rcept_no
            LIMIT :limit
            """;

    public static final String COUNT_WITHOUT_DETAIL = """
            SELECT count(*)
            FROM disclosure
            WHERE processing_stage = 'BACKFILLED' AND NOT is_correction AND confidence IS NULL
                AND type_code IN (:types)
            """;

    // 유형 재계산 배치는 버전을 올리지 않으므로 유형도 함께 본다
    public static final String UPDATE_DETAIL = """
            UPDATE disclosure
            SET sub_type = :subType, confidence = :confidence, facts = CAST(:facts AS jsonb), version = version + 1
            WHERE rcept_no = :rceptNo AND version = :version AND type_code = :typeCode
            """;

    public static final String SELECT_LIST_BY_DATE = """
            SELECT d.rcept_no, d.corp_name, d.corp_cls, t.label_ko, d.is_correction, d.first_seen_at
            FROM disclosure d
            LEFT JOIN disclosure_type t ON t.type_code = d.type_code
            WHERE d.rcept_dt = :date AND (NOT :importantOnly OR t.is_important)
            ORDER BY date_trunc('minute', d.first_seen_at) DESC NULLS LAST, d.first_seen_at, d.rcept_no DESC
            """;

    private DisclosureSql() {
    }
}
