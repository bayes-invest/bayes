"""사건 하나의 CAR와 실제 주가 변화 (REQ-STAT-06, 09, 10, 14, 40, 41, OQ-11)."""

import datetime as dt
import math
from typing import Dict, List, Optional

from stats.calendar import index_of
from stats.model import fit_market_model
from stats.returns import daily_returns
from stats.types import NO_ESTIMATION, NO_PRICE, WINDOWS, Bar, EventResult

STARTS = (0, -1)
LAST_OFFSET = max(WINDOWS)
# 곱셈 오차로 정확히 0%, -5%인 값이 구간 경계를 넘지 않게 맞추는 자릿수
RET_DIGITS = 12


def compute_event(
    days: List[dt.date],
    d0: dt.date,
    bars: List[Bar],
    index_closes: Dict[str, Dict[dt.date, float]],
    stock_ret: Optional[Dict[dt.date, Optional[float]]] = None,
    index_ret: Optional[Dict[str, Dict[dt.date, Optional[float]]]] = None,
) -> EventResult:
    """index_closes는 {'KOSPI': {날짜: 종가}, 'KOSDAQ': {...}}. stock_ret, index_ret는 미리 계산한 값(같은 종목 반복 계산 방지)."""
    i0 = index_of(days, d0)
    complete = i0 is not None and i0 + LAST_OFFSET < len(days)
    empty = {(s, k): None for s in STARTS for k in WINDOWS}
    no_rets = {k: None for k in WINDOWS}

    # REQ-STAT-40: 공시 당시 시장은 D0 행의 시장. 행이 없으면 NO_PRICE
    d0_bar = next((b for b in bars if b.trade_date == d0), None)
    if i0 is None or d0_bar is None:
        return EventResult(None, None, empty, NO_PRICE, complete, no_rets)
    market = d0_bar.market

    if stock_ret is None:
        stock_ret = daily_returns(days, bars)
    market_ret = index_ret[market] if index_ret is not None else index_returns(days, index_closes[market])

    # REQ-STAT-06, 40: D0 시장의 지수를 추정 구간과 계산 창 전체에 쓴다
    fit = fit_market_model(days, d0, stock_ret, market_ret)
    if fit is None:
        return EventResult(market, None, empty, NO_ESTIMATION, complete, no_rets)

    # 명세 §10.3: AR = R - (alpha + beta * Rm), CAR = AR 합. 창 안에 값이 없는 날이 있으면 None
    ar = {}
    for offset in range(min(STARTS), LAST_OFFSET + 1):
        i = i0 + offset
        if i < 0 or i >= len(days):
            ar[offset] = None
            continue
        r, rm = stock_ret.get(days[i]), market_ret.get(days[i])
        ar[offset] = None if r is None or rm is None else r - (fit.alpha + fit.beta * rm)

    cars = {(s, k): _sum(ar, s, k) for s in STARTS for k in WINDOWS}
    # REQ-STAT-41: 지수가 없어 CAR를 못 내는 창은 주가 변화도 비운다
    rets = {k: None if cars[(0, k)] is None else _compound([stock_ret[d] for d in days[i0:i0 + k + 1]]) for k in WINDOWS}
    return EventResult(market, fit.model, cars, None, complete, rets)


def index_returns(days: List[dt.date], closes: Dict[dt.date, float]) -> Dict[dt.date, Optional[float]]:
    """지수 일별 수익률. 직전 거래일 종가가 없으면 None."""
    result = {}
    for prev, d in zip(days, days[1:]):
        a, b = closes.get(prev), closes.get(d)
        result[d] = None if a is None or b is None or a == 0 else b / a - 1
    return result


def _compound(returns):
    return round(math.prod(1 + r for r in returns) - 1, RET_DIGITS) + 0.0


def _sum(ar, start, end):
    values = [ar[o] for o in range(start, end + 1)]
    return None if any(v is None for v in values) else sum(values)
