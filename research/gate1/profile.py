"""공시 전후 일별 AR 프로필과 백필 D0 후보 (OQ-11 후속, PLAN-56)."""

import datetime as dt
from collections import defaultdict
from typing import Dict, List, NamedTuple, Optional

import numpy as np

from stats.calendar import index_of, is_trading_day, next_trading_day
from stats.types import Fit

OFFSETS = tuple(range(-5, 6))


class ProfileSample(NamedTuple):
    """프로필 입력 한 사건. ar 키는 D0 기준 거래일 차이."""

    type_code: str
    excluded_reason: Optional[str]
    complete: bool
    ar: Dict[int, Optional[float]]


class ProfileRow(NamedTuple):
    mean_ar: float
    median_ar: float
    n: int


def event_ar(
    days: List[dt.date],
    d0: dt.date,
    fit: Fit,
    stock_ret: Dict[dt.date, Optional[float]],
    market_ret: Dict[dt.date, Optional[float]],
    offsets=OFFSETS,
) -> Dict[int, Optional[float]]:
    """D0 기준 거래일 차이별 AR. 달력 밖이거나 수익률이 없는 날은 None."""
    i0 = index_of(days, d0)
    result = {}
    for offset in offsets:
        i = None if i0 is None else i0 + offset
        if i is None or i < 0 or i >= len(days):
            result[offset] = None
            continue
        r, rm = stock_ret.get(days[i]), market_ret.get(days[i])
        # 명세 §10.3: AR = R - (alpha + beta * Rm)
        result[offset] = None if r is None or rm is None else r - (fit.alpha + fit.beta * rm)
    return result


def profile(samples: List[ProfileSample]) -> Dict[tuple, ProfileRow]:
    """키는 (type_code, offset). 시장을 나누지 않는다(ALL)."""
    groups = defaultdict(list)
    for s in samples:
        # REQ-STAT-12와 같게 제외 사유가 있거나 complete가 아닌 사건은 뺀다
        if s.excluded_reason is not None or not s.complete:
            continue
        for offset, ar in s.ar.items():
            if ar is not None:
                groups[(s.type_code, offset)].append(ar)
    return {key: ProfileRow(float(np.mean(v)), float(np.median(v)), len(v)) for key, v in sorted(groups.items())}


def filing_day_d0(days: List[dt.date], rcept_dt: dt.date) -> Optional[dt.date]:
    """창 후보 (b): 접수일이 거래일이면 접수일, 아니면 다음 거래일. 달력이 그 날까지 없으면 None."""
    if is_trading_day(days, rcept_dt):
        return rcept_dt
    return next_trading_day(days, rcept_dt)


def next_day_d0(days: List[dt.date], rcept_dt: dt.date) -> Optional[dt.date]:
    """창 후보 (a), (c): 접수일 다음 거래일(#57 전의 REQ-STAT-03). 달력이 그 날까지 없으면 None."""
    return next_trading_day(days, rcept_dt)
