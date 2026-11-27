"""시장모형 추정 (REQ-STAT-07, REQ-STAT-08, REQ-STAT-13, REQ-STAT-14)."""

import datetime as dt
from typing import Dict, List, Optional

import numpy as np

from stats.calendar import index_of
from stats.types import MARKET_ADJ, MARKET_MODEL, Fit

ESTIMATION_START = -250
ESTIMATION_END = -30
MIN_OBSERVATIONS = 120


def fit_market_model(
    days: List[dt.date],
    d0: dt.date,
    stock_ret: Dict[dt.date, Optional[float]],
    index_ret: Dict[dt.date, Optional[float]],
) -> Optional[Fit]:
    """추정 구간 D-250 ~ D-30. 달력이 D-250에 닿지 않으면 None(NO_ESTIMATION)."""
    i0 = index_of(days, d0)
    if i0 is None or i0 + ESTIMATION_START < 0:
        return None

    # 명세 §10.3: D-250 ~ D-30(양 끝 포함), 종목과 지수 수익률이 모두 있는 날만 관측치
    xs, ys = [], []
    for d in days[i0 + ESTIMATION_START:i0 + ESTIMATION_END + 1]:
        x, y = index_ret.get(d), stock_ret.get(d)
        if x is not None and y is not None:
            xs.append(x)
            ys.append(y)

    # 명세 §10.3: 120일 미만이면 시장조정모형
    if len(xs) < MIN_OBSERVATIONS:
        return Fit(MARKET_ADJ, 0.0, 1.0)

    # OLS: beta = cov(x, y) / var(x), alpha = mean(y) - beta * mean(x)
    x = np.asarray(xs)
    y = np.asarray(ys)
    dx = x - x.mean()
    var = float(np.dot(dx, dx))
    if var == 0.0:
        return Fit(MARKET_ADJ, 0.0, 1.0)
    beta = float(np.dot(dx, y - y.mean())) / var
    alpha = float(y.mean() - beta * x.mean())
    return Fit(MARKET_MODEL, alpha, beta)
