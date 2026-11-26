-- V5__stats.sql
-- 통계: 공시별 이벤트 수익률과 유형별 통계 (REQ-DB-03, REQ-DB-13, REQ-DB-14, PLAN-50)

-- 공시별 이벤트 수익률. eventReturnJob이 접수번호 단위로 upsert한다 (REQ-STAT-29)
-- car_0_k는 CAR(0, +k), car_m1_k는 CAR(-1, +k)다. 집계는 car_0_k만 쓰고 car_m1_k는 백필 D0 비교용이다 (OQ-11, PLAN-50 D1)
CREATE TABLE event_return (
    rcept_no        char(14) PRIMARY KEY REFERENCES disclosure (rcept_no),
    d0              date NOT NULL,
    market          varchar(8) CHECK (market IN ('KOSPI', 'KOSDAQ')),
    model           varchar(16) CHECK (model IN ('MARKET_MODEL', 'MARKET_ADJ')),
    car_0_0         double precision,
    car_0_1         double precision,
    car_0_5         double precision,
    car_0_20        double precision,
    car_m1_0        double precision,
    car_m1_1        double precision,
    car_m1_5        double precision,
    car_m1_20       double precision,
    excluded_reason varchar(16) CHECK (excluded_reason IN ('CONTAMINATED', 'NO_PRICE', 'NO_ESTIMATION', 'DUPLICATE')),
    complete        boolean NOT NULL
);

COMMENT ON COLUMN event_return.market IS '공시 당시 시장(D0 행의 시장, REQ-STAT-40). NO_PRICE면 NULL';
COMMENT ON COLUMN event_return.complete IS '달력이 D+20까지 찼는지. 집계는 complete 행만 쓴다 (PLAN-50 D4)';

-- 유형별 통계. typeStatJob이 한 쿼리로 다시 쓴다 (REQ-STAT-22)
CREATE TABLE type_stat (
    type_code   varchar(32) NOT NULL REFERENCES disclosure_type (type_code),
    sub_type    varchar(32) NOT NULL DEFAULT '-',
    market      varchar(8) NOT NULL CHECK (market IN ('KOSPI', 'KOSDAQ', 'ALL')),
    win         smallint NOT NULL CHECK (win IN (0, 1, 5, 20)),
    mean_car    double precision NOT NULL,
    median_car  double precision NOT NULL,
    win_rate    double precision NOT NULL,
    std_car     double precision,
    t_stat      double precision,
    sample_n    integer NOT NULL,
    period_from date NOT NULL,
    period_to   date NOT NULL,
    visible     boolean NOT NULL,
    PRIMARY KEY (type_code, sub_type, market, win)
);

COMMENT ON COLUMN type_stat.std_car IS '윈저라이즈한 CAR의 표본 표준편차. 표본 1건이면 NULL';
COMMENT ON COLUMN type_stat.t_stat IS 'mean_car / (std_car / sqrt(sample_n)). std_car가 NULL이거나 0이면 NULL';

-- 종목별 공시 이력(웹 /c/{stockCode})과 오염 판정 후보 조회(stock_code IN, d0 범위)를 위한 인덱스 (REQ-DB-09)
CREATE INDEX disclosure_stock_d0_idx ON disclosure (stock_code, d0 DESC);

-- 유형, 세부 유형별 D0 범위 조회를 위한 인덱스 (REQ-DB-09)
CREATE INDEX disclosure_type_sub_d0_idx ON disclosure (type_code, sub_type, d0);
