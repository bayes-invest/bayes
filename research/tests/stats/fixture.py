"""테스트 달력과 시세 만들기."""

import datetime as dt
import math

from stats.types import Bar

KST = dt.timezone(dt.timedelta(hours=9))


def weekdays(start: dt.date, n: int, skip=()):
    """start부터 평일 n개. skip에 있는 날(공휴일)은 뺀다."""
    days = []
    d = start
    while len(days) < n:
        if d.weekday() < 5 and d not in skip:
            days.append(d)
        d += dt.timedelta(days=1)
    return days


def index_returns(days, scale=0.01, phase=0.0):
    """날짜마다 다른 결정적 지수 수익률. 첫날은 없다."""
    return {d: scale * math.sin(0.7 * i + phase) for i, d in enumerate(days) if i > 0}


def closes_from_returns(days, returns, start=1000.0):
    closes = {days[0]: start}
    for prev, d in zip(days, days[1:]):
        closes[d] = closes[prev] * (1 + returns[d])
    return closes


def bars_from_returns(days, returns, market="KOSPI", start=10000.0, volume=1000):
    """returns[d]가 그날 수익률이 되는 시세. 첫날은 기준 행."""
    bars = [Bar(days[0], market, start, 0.0, volume)]
    close = start
    for d in days[1:]:
        new = close * (1 + returns[d])
        bars.append(Bar(d, market, new, new - close, volume))
        close = new
    return bars
