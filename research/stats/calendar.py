"""거래일과 D0 (REQ-DATA-07, REQ-STAT-02, REQ-STAT-03)."""

import bisect
import datetime as dt
from typing import List, Optional

KST = dt.timezone(dt.timedelta(hours=9))
MARKET_CLOSE = dt.time(15, 30)


def event_day(days: List[dt.date], first_seen_at: Optional[dt.datetime], rcept_dt: dt.date) -> Optional[dt.date]:
    """D0. days는 코스피 지수 행이 있는 날짜(오름차순). 달력이 그 날까지 없으면 None."""
    # 명세 §10.2: 백필(수집 시각 없음)은 rcept_dt부터 첫 거래일(그날 포함)
    if first_seen_at is None:
        i = bisect.bisect_left(days, rcept_dt)
        return days[i] if i < len(days) else None

    # 명세 §10.2: 거래일 15:30 미만 수집은 그날, 그 밖은 다음 거래일
    local = first_seen_at.astimezone(KST) if first_seen_at.tzinfo else first_seen_at
    seen_date = local.date()
    if is_trading_day(days, seen_date) and local.time() < MARKET_CLOSE:
        return seen_date
    return next_trading_day(days, seen_date)


def is_trading_day(days: List[dt.date], d: dt.date) -> bool:
    i = bisect.bisect_left(days, d)
    return i < len(days) and days[i] == d


def next_trading_day(days: List[dt.date], d: dt.date) -> Optional[dt.date]:
    """d보다 뒤의 첫 거래일."""
    i = bisect.bisect_right(days, d)
    return days[i] if i < len(days) else None


def index_of(days: List[dt.date], d: dt.date) -> Optional[int]:
    i = bisect.bisect_left(days, d)
    return i if i < len(days) and days[i] == d else None
