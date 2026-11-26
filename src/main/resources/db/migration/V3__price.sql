-- V3__price.sql
-- 가격: 종목 마스터, 일별 시세, 지수 일봉 (REQ-DB-03). 출처는 KRX Open API (ADR-0008)

-- 종목 마스터. stockMasterJob이 그날 종목기본정보로 upsert하고, 목록에서 빠진 종목은 listed=false로 둔다 (PLAN-46 D2)
-- corp_code는 DART corpCode.xml 매핑 이슈에서 채운다. 그 전까지 NULL이다 (PLAN-46 D1)
CREATE TABLE stock_master (
    stock_code    char(6) PRIMARY KEY,
    corp_code     char(8) UNIQUE,
    name          varchar(100) NOT NULL,
    market        varchar(8) NOT NULL CHECK (market IN ('KOSPI', 'KOSDAQ')),
    listed        boolean NOT NULL,
    listed_shares bigint,
    updated_at    timestamptz NOT NULL DEFAULT now()
);

-- 봇 종목명 검색의 앞부분 일치(name LIKE :prefix || '%')를 위한 인덱스 (REQ-BOT-16)
CREATE INDEX idx_stock_master_name_prefix ON stock_master (name varchar_pattern_ops);

COMMENT ON COLUMN stock_master.listed_shares IS '현재 상장주식수. 일봉에는 두지 않는다 (REQ-DATA-08)';

-- 일별 시세. 유가, 코스닥 일별매매정보만 적재한다 (REQ-DB-10)
-- 상장폐지 종목의 폐지 전 행도 들어가므로 stock_master 외래키를 두지 않는다 (REQ-DATA-12, PLAN-46 D2)
CREATE TABLE daily_price (
    stock_code char(6) NOT NULL,
    trade_date date NOT NULL,
    market     varchar(8) NOT NULL CHECK (market IN ('KOSPI', 'KOSDAQ')),
    close      numeric(14, 2) NOT NULL,
    change     numeric(14, 2) NOT NULL,
    volume     bigint NOT NULL,
    PRIMARY KEY (stock_code, trade_date)
) PARTITION BY RANGE (trade_date);

COMMENT ON COLUMN daily_price.market IS '그날 일별매매정보의 MKT_NM. 공시 당시 시장은 D0 행의 값이다 (REQ-STAT-40)';
COMMENT ON COLUMN daily_price.change IS '전일대비(부호 포함). 일별 수익률은 close / (close - change) - 1 (REQ-STAT-37)';

-- 연도 파티션을 만든다. 이름은 daily_price_{연도}. 이미 있으면 아무것도 하지 않는다 (REQ-DB-11)
-- 다음 해 파티션은 12월에 dailyPricePartitionJob이 이 함수로 만든다. 식별자를 앱에서 이어 붙이지 않으려고 DB 함수에 둔다
CREATE FUNCTION create_daily_price_partition(p_year int) RETURNS void
    LANGUAGE plpgsql AS
$$
BEGIN
    EXECUTE format('CREATE TABLE IF NOT EXISTS %I PARTITION OF daily_price FOR VALUES FROM (%L) TO (%L)',
                   'daily_price_' || p_year, make_date(p_year, 1, 1), make_date(p_year + 1, 1, 1));
END;
$$;

-- 백필 시작(2020-10-01, PLAN-46 D4)부터 다음 해까지
SELECT create_daily_price_partition(y) FROM generate_series(2020, 2027) AS y;

-- 파티션 범위 밖 날짜를 받는 자리. 여기에 행이 있으면 그 연도 파티션을 만들 수 없으므로 파티션 배치가 미리 만든다
CREATE TABLE daily_price_default PARTITION OF daily_price DEFAULT;

-- 지수 일봉. 코스피 행이 있는 날이 거래일이다 (REQ-DB-12, REQ-DATA-07, PLAN-46 D3)
CREATE TABLE market_index (
    index_code varchar(8) NOT NULL CHECK (index_code IN ('KOSPI', 'KOSDAQ')),
    trade_date date NOT NULL,
    close      numeric(10, 2) NOT NULL,
    PRIMARY KEY (index_code, trade_date)
);
