-- V5_2__holiday.sql
-- 공휴일: 공시가 없는 날의 이유와 다가오는 휴장일 (REQ-DATA-16, REQ-WEB-38). 통계의 거래일 달력에는 쓰지 않는다

-- 특일 정보에서 받은 이름 그대로 둔다. 하루에 이름이 둘일 수 있어 받은 순서(seq)로 구분한다
CREATE TABLE holiday (
    holiday_date date NOT NULL,
    seq          smallint NOT NULL,
    name         varchar(100) NOT NULL,
    PRIMARY KEY (holiday_date, seq)
);
