-- V2__collector.sql
-- 수집: 공시 원장

-- 공시 원장. 수집 단계가 접수번호 단위로 한 번만 넣는다 (INSERT ... ON CONFLICT DO NOTHING)
-- type_code의 외래키는 disclosure_type을 만드는 마이그레이션에서 붙인다
CREATE TABLE disclosure (
    rcept_no          char(14) PRIMARY KEY,
    corp_code         char(8) NOT NULL,
    stock_code        char(6),
    corp_name         varchar(100) NOT NULL,
    report_nm         varchar(300) NOT NULL,
    rcept_dt          date NOT NULL,
    first_seen_at     timestamptz,
    is_correction     boolean NOT NULL DEFAULT false,
    original_rcept_no char(14),
    type_code         varchar(32),
    sub_type          varchar(32),
    confidence        varchar(16) CHECK (confidence IN ('CERTAIN', 'UNCERTAIN')),
    facts             jsonb,
    d0                date,
    processing_stage  varchar(16) NOT NULL
        CHECK (processing_stage IN ('COLLECTED', 'CLASSIFIED', 'SUMMARIZED', 'COMPLETED', 'FAILED', 'BACKFILLED')),
    stage_updated_at  timestamptz NOT NULL,
    retry_count       smallint NOT NULL DEFAULT 0,
    version           bigint NOT NULL DEFAULT 0,
    created_at        timestamptz NOT NULL DEFAULT now()
);

-- 백필 공시는 수집 시각이 없어 first_seen_at이 NULL이다
COMMENT ON COLUMN disclosure.first_seen_at IS '실시간 수집 시각. 백필 공시는 NULL';
