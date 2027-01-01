-- V5_3__price_change.sql
-- 실제 주가 변화와 구간별 건수 (REQ-DB-13, REQ-DB-14, REQ-STAT-41, REQ-STAT-42, PLAN-98)

-- ret_0_k는 D-1 종가 대비 D+k 종가의 변화. 같은 창의 car_0_k가 NULL이면 같이 NULL이다
ALTER TABLE event_return
    ADD COLUMN ret_0_0  double precision,
    ADD COLUMN ret_0_1  double precision,
    ADD COLUMN ret_0_5  double precision,
    ADD COLUMN ret_0_20 double precision;

-- 이미 계산한 행은 ret_0_k가 없다. 다음 eventReturnJob이 다시 계산하게 미완료로 되돌린다
UPDATE event_return SET complete = false;

-- type_stat은 typeStatJob이 전부 다시 쓴다
DELETE FROM type_stat;

-- *_bins는 -15%, -10%, -5%, 0, 5%, 10%, 15%를 경계로 나눈 8구간 건수. 합은 sample_n과 같다
ALTER TABLE type_stat
    ADD COLUMN mean_ret     double precision NOT NULL,
    ADD COLUMN median_ret   double precision NOT NULL,
    ADD COLUMN ret_win_rate double precision NOT NULL,
    ADD COLUMN car_bins     integer[] NOT NULL CHECK (cardinality(car_bins) = 8),
    ADD COLUMN ret_bins     integer[] NOT NULL CHECK (cardinality(ret_bins) = 8);
