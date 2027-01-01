-- 상세 조사 표본 (#84, PLAN-84). 같은 DB면 항상 같은 공시가 나온다 (md5 순서)
-- purpose: main = 유형별 10건(정정 포함), vocab = 증자방식, 발행방법 문구 확인용, form = 공급계약 서식과 공시유보 확인용
COPY (
WITH base AS (
    SELECT rcept_no, corp_code, type_code, corp_cls, is_correction, original_rcept_no, rcept_dt, report_nm,
           CASE WHEN type_code = 'BUYBACK' AND report_nm LIKE '%신탁%' THEN 'TRUST'
                WHEN type_code = 'SUPPLY_CONTRACT' AND report_nm LIKE '%자율공시%' THEN 'VOLUNTARY'
                ELSE '-' END AS variant
    FROM disclosure WHERE type_code <> 'OTHER'
), spread AS (
    SELECT *, row_number() OVER (PARTITION BY type_code, is_correction, variant, extract(year FROM rcept_dt)
                                 ORDER BY md5(rcept_no), rcept_no) AS in_year
    FROM base
), ranked AS (
    SELECT *, row_number() OVER (PARTITION BY type_code, is_correction, variant
                                 ORDER BY in_year, md5(rcept_no), rcept_no) AS rn
    FROM spread
), picked AS (
    SELECT *, CASE
        WHEN type_code IN ('BUYBACK', 'SUPPLY_CONTRACT') AND rn <= CASE WHEN is_correction THEN 1 ELSE 4 END THEN 'main'
        WHEN type_code NOT IN ('BUYBACK', 'SUPPLY_CONTRACT') AND rn <= CASE WHEN is_correction THEN 3 ELSE 7 END THEN 'main'
        WHEN NOT is_correction AND type_code = 'RIGHTS_ISSUE' AND rn <= 67 THEN 'vocab'
        WHEN NOT is_correction AND type_code = 'CB_ISSUE' AND rn <= 47 THEN 'vocab'
        WHEN NOT is_correction AND type_code = 'SUPPLY_CONTRACT' AND rn <= 34 THEN 'form'
        END AS purpose
    FROM ranked
)
SELECT purpose, type_code, variant, rcept_no, corp_code, corp_cls, is_correction, coalesce(original_rcept_no, '') AS original_rcept_no,
       to_char(rcept_dt, 'YYYYMMDD') AS rcept_dt, trim(report_nm) AS report_nm
FROM picked WHERE purpose IS NOT NULL
ORDER BY purpose, type_code, is_correction, variant, rcept_no
) TO STDOUT WITH (FORMAT csv, HEADER);
