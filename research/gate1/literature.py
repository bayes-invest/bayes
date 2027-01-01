"""선행 연구의 공시 효과 부호 (REQ-GATE-07, PLAN-56 D1). 출처는 RESULT.md에 함께 싣는다.

원문 페이지(초록, 보고서 본문)에서 확인한 내용만 적는다. 선행 연구의 공시일은 접수일이다.
"""

from typing import Dict, NamedTuple, Tuple


class Study(NamedTuple):
    citation: str
    sample: str
    window: str
    finding: str


class Literature(NamedTuple):
    sign: int
    studies: Tuple[Study, ...]
    note: str = ""


class Unsigned(NamedTuple):
    reason: str
    studies: Tuple[Study, ...]


LITERATURE: Dict[str, Literature] = {
    "RIGHTS_ISSUE": Literature(-1, (
        Study("장승현, 윤평식 (2022), 주주배정방식 유상증자의 할인율과 발행가격 및 청약률에 관한 연구, 한국증권학회지 51(2)",
              "2004 ~ 2016년 주주배정 후 실권주 일반공모 407건(유가증권 88, 코스닥 319)", "CAR(-1,+1), 시장조정모형",
              "최초 공시에 부정적 반응, 3일 CAR -13.83% (1% 유의)"),
    ), "주주배정 방식만 다룬다. 우리 유형은 제3자배정을 함께 담는다. 배정 방식별 비교는 GATE-12 조건 절에 있다"),
    "BUYBACK": Literature(1, (
        Study("황현영 (2024), 주주가치 제고를 위한 자기주식 제도의 개선과제, 자본시장연구원 이슈보고서 24-13",
              "2019 ~ 2023년 자기주식 직접 취득 공시 759건", "공시일부터 2일, 10일",
              "2일 누적초과수익률 약 2.8%, 공시 후 10일간 유의한 양(+)"),
    )),
    "STOCK_CANCEL": Literature(1, (
        Study("김수정, 이윤구, 설원식 (2005), 이익소각 공시가 주주의 부에 미치는 영향, 대한경영학회지 18(1)",
              "2001.4 ~ 2003.12 유가증권시장 상장기업", "초록에 없음",
              "이익소각 공시 시점 전후 유의한 양(+)의 초과수익률"),
    ), "당시 이익소각은 소각 목적의 취득이다. 우리 유형은 이미 가진 자기주식의 소각 결정을 담는다"),
    "BONUS_ISSUE": Literature(1, (
        Study("류두진, 양희진, 주강진, 정준영 (2017), 주식분할과 무상증자: 결정요인과 공시효과에 대한 실증분석, 한국증권학회지 46(4)",
              "2008.9 ~ 2015.12 유가증권, 코스닥 상장기업", "초록에 없음",
              "무상증자 공시에 시장이 양(+)으로 반응하고 주식분할보다 뚜렷하다"),
    )),
    "SUPPLY_CONTRACT": Literature(1, (
        Study("우민철, 박수철 (2017), 중요 공시에 대한 시장반응: 단일판매 공급계약 공시를 대상으로, 경영연구 32(1)",
              "공시 6,072건, 982개 기업", "공시 당일, 다음 날",
              "공시 당일 주가를 유의하게 올리고, 다음 날 초과수익률이 하락하는 반전"),
    )),
}

_METHODS_2010 = Study(
    "주주배정 유상증자와 제3자 배정 유상증자 방식에 따른 기업특성과 자본시장의 반응 (2010), 경영교육연구 59",
    "2000 ~ 2007년 유가증권시장 140개 기업", "-10일 ~ 결정보고서 제출일 이후, 시장조정모형",
    "주주배정은 +1일에 유의한 음(-), 제3자배정은 당일 큰 폭의 양(+)")

# 유상증자 배정 방식별 부호 (PLAN-89, REQ-GATE-12의 조건). 부호는 계산하기 전에 정했다
RIGHTS_ISSUE_METHODS: Dict[str, Literature] = {
    "SHAREHOLDER": Literature(-1, LITERATURE["RIGHTS_ISSUE"].studies + (_METHODS_2010,)),
    "THIRD_PARTY": Literature(1, (_METHODS_2010,),
                              "초록만 확인했다. 저자와 제3자배정의 유의성은 초록에 없다"),
}
RIGHTS_ISSUE_METHODS_UNSIGNED: Dict[str, Unsigned] = {
    "PUBLIC": Unsigned("공시일 반응을 배정 방식별로 나눠 본 국내 연구를 찾지 못했다", ()),
}

# 부호를 정하지 않은 유형. GATE-07 셈에서 빠진다
UNSIGNED: Dict[str, Unsigned] = {
    "CB_ISSUE": Unsigned("연구마다 부호와 유의성이 엇갈린다", (
        Study("박진우, 백재승 (2003), 전환사채 발행과 주주 부의 극대화, 재무관리연구 20(2)",
              "1981 ~ 1999년 전환증권 발행", "초록에 없음", "발행 공시가 기업가치에 양(+). 재벌 사모 전환사채는 유의한 음(-)"),
        Study("정무권, 차명준 (2009), 전환사채 발행과 기업의 성장성, 재무관리연구 26(3)",
              "초록에 없음", "초록에 없음", "발행 공시일 전후 주가반응은 유의하지 않다"),
    )),
    "MAJOR_STAKE": Unsigned("원문을 확인한 국내 실증 연구를 찾지 못했다. 보유 목적과 증감 방향이 섞인 유형이다", ()),
}
