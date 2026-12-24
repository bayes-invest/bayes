-- V4__classifier.sql
-- 분류: 공시 유형 테이블과 공시 유형 외래키 (REQ-DB-06, REQ-CLS-01, REQ-CLS-10)

-- 유형 정규식과 중요 여부의 유일한 출처. 정규식은 공백을 지운 report_nm에 맞추고, 앞의 정정 머리말 하나를 허용한다
CREATE TABLE disclosure_type (
    type_code    varchar(32) PRIMARY KEY
        CHECK (type_code IN ('RIGHTS_ISSUE', 'CB_ISSUE', 'BUYBACK', 'STOCK_CANCEL', 'BONUS_ISSUE',
                             'SUPPLY_CONTRACT', 'MAJOR_STAKE', 'OTHER')),
    label_ko     varchar(40) NOT NULL,
    name_regex   varchar(300),
    is_important boolean NOT NULL,
    enabled      boolean NOT NULL DEFAULT true,
    -- OTHER만 정규식이 없다
    CONSTRAINT disclosure_type_regex_only_other CHECK ((type_code = 'OTHER') = (name_regex IS NULL))
);

-- 자회사, 종속회사 공시와 유무상증자는 앵커로 빠져 OTHER가 된다 (PLAN-48 D3, D4). 대량보유는 중요 공시가 아니다 (PLAN-48 D1)
INSERT INTO disclosure_type (type_code, label_ko, name_regex, is_important) VALUES
    ('RIGHTS_ISSUE', '유상증자',
     '^(\[[^\]]+\])?(주요사항보고서\(유상증자결정\)|유상증자결정)$', true),
    ('CB_ISSUE', '전환사채 발행',
     '^(\[[^\]]+\])?(주요사항보고서\(전환사채권발행결정\)|전환사채권발행결정)$', true),
    ('BUYBACK', '자기주식 취득',
     '^(\[[^\]]+\])?(주요사항보고서\((자기주식취득결정|자기주식취득신탁계약체결결정)\)|자기주식취득결정|자기주식취득신탁계약체결결정)$', true),
    ('STOCK_CANCEL', '주식 소각',
     '^(\[[^\]]+\])?(주요사항보고서\(주식소각결정\)|주식소각결정)$', true),
    ('BONUS_ISSUE', '무상증자',
     '^(\[[^\]]+\])?(주요사항보고서\(무상증자결정\)|무상증자결정)$', true),
    ('SUPPLY_CONTRACT', '단일판매, 공급계약',
     '^(\[[^\]]+\])?단일판매[ㆍ·]공급계약체결(\(자율공시\))?$', true),
    ('MAJOR_STAKE', '대량보유',
     '^(\[[^\]]+\])?주식등의대량보유상황보고서(\((일반|약식)\))?$', false),
    ('OTHER', '기타', NULL, false);

-- V2에서 미룬 외래키. 이 시점의 disclosure.type_code는 모두 NULL이다
ALTER TABLE disclosure
    ADD CONSTRAINT disclosure_type_code_fk FOREIGN KEY (type_code) REFERENCES disclosure_type (type_code);

-- 정정 공시의 원 공시 조회: 같은 회사, 같은 유형에서 접수번호가 앞선 가장 늦은 공시 (REQ-COL-25)
CREATE INDEX disclosure_corp_type_rcept_idx ON disclosure (corp_code, type_code, rcept_no);
