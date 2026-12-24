-- V5_1__disclosure_list_index.sql
-- 웹 공시 목록: 하루치 공시 조회 (REQ-WEB-21, REQ-WEB-30)

-- WHERE rcept_dt = :date. 정렬은 하루치(수백 건)라 인덱스에 넣지 않는다
CREATE INDEX disclosure_rcept_dt_idx ON disclosure (rcept_dt);
