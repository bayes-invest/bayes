-- V2_1__disclosure_corp_cls.sql
-- 수집 보강: DART 목록의 상장 구분을 남긴다 (REQ-COL-36, REQ-DB-07)

-- DART 목록의 corp_cls는 조회 시점 값이다. 상장폐지된 회사는 E로 나오므로 공시 당시 시장이 아니다 (OQ-22)
ALTER TABLE disclosure ADD COLUMN corp_cls char(1);

COMMENT ON COLUMN disclosure.corp_cls IS 'DART 목록의 상장 구분(Y, K, E). 조회 시점 값이라 공시 당시 시장이 아니다. V2_1 이전 행은 NULL';
