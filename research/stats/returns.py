"""일별 수익률 (REQ-STAT-37, REQ-STAT-39, REQ-STAT-10)."""

import datetime as dt
from typing import Dict, List, Optional

from stats.types import Bar

# 기준가와 직전 종가 비교 허용 오차. 가격은 소수 둘째 자리까지라 이보다 작은 차이는 같은 값이다
PRICE_EPS = 1e-6


def daily_returns(days: List[dt.date], bars: List[Bar]) -> Dict[dt.date, Optional[float]]:
    """종목 행이 있는 날마다 수익률. 값이 없는 날은 None."""
    position = {d: i for i, d in enumerate(days)}
    by_date = {b.trade_date: b for b in bars}
    return {b.trade_date: _one_day(b, position, days, by_date) for b in bars}


def _one_day(bar, position, days, by_date):
    i = position.get(bar.trade_date)
    if i is None or i == 0:
        return None

    # REQ-STAT-10: 거래정지일(거래량 0)은 값이 없다
    if bar.volume == 0:
        return None

    # REQ-STAT-39: 직전 거래일에 종목 행이 없으면 기준가가 다시 정해진 날이다
    prev = by_date.get(days[i - 1])
    if prev is None:
        return None

    # REQ-STAT-37: 기준가 = 종가 - 전일대비
    base = bar.close - bar.change
    if base <= 0:
        return None

    # REQ-STAT-39: 기준가가 직전 종가와 다르고 직전 거래량이 0이면 정지 뒤 재상장
    if abs(base - prev.close) > PRICE_EPS and prev.volume == 0:
        return None
    return bar.close / base - 1
