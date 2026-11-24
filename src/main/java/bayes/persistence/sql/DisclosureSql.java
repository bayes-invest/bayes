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

    private DisclosureSql() {
    }
}
