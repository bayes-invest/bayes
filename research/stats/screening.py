"""오염과 중복 판정 (REQ-STAT-11, REQ-STAT-14)."""

import datetime as dt
from typing import List, Optional

from stats.calendar import index_of
from stats.types import CONTAMINATED, DUPLICATE, Event

CONTAMINATION_BEFORE = 5
CONTAMINATION_AFTER = 20


def screen(target: Event, same_stock: List[Event], days: List[dt.date]) -> Optional[str]:
    """CONTAMINATED, DUPLICATE 또는 None. same_stock에 target 자신이 있어도 된다."""
    others = [e for e in same_stock if e.rcept_no != target.rcept_no and e.stock_code == target.stock_code
              and not e.is_correction]
    lo, hi = _window(target.d0, days)

    # 명세 §10.3: D-5 ~ D+20에 자신 외의 중요 공시. 같은 유형, 같은 D0(중복)끼리는 오염이 아니다
    for e in others:
        same_event = e.type_code == target.type_code and e.d0 == target.d0
        if e.is_important and not same_event and lo <= e.d0 <= hi:
            return CONTAMINATED

    # PLAN-50 D3: 같은 유형, 같은 D0에 접수번호가 앞선 공시가 있으면 중복
    for e in others:
        if e.type_code == target.type_code and e.d0 == target.d0 and e.rcept_no < target.rcept_no:
            return DUPLICATE
    return None


def _window(d0, days):
    i = index_of(days, d0)
    if i is None:
        return d0, d0
    lo = days[i - CONTAMINATION_BEFORE] if i - CONTAMINATION_BEFORE >= 0 else dt.date.min
    hi = days[i + CONTAMINATION_AFTER] if i + CONTAMINATION_AFTER < len(days) else dt.date.max
    return lo, hi
