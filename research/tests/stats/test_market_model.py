import datetime as dt

import pytest

from stats.model import fit_market_model
from stats.types import MARKET_ADJ, MARKET_MODEL
from tests.stats.fixture import index_returns, weekdays

pytestmark = pytest.mark.req("REQ-STAT-07", "REQ-STAT-08", "REQ-STAT-13", "REQ-STAT-14")

DAYS = weekdays(dt.date(2021, 1, 4), 320)
I0 = 280
D0 = DAYS[I0]
ALPHA, BETA = 0.001, 1.5
MKT = index_returns(DAYS)


def day(offset):
    return DAYS[I0 + offset]


def stock_on(offsets):
    """offsets(D0 기준) 날에만 alpha + beta * 지수 수익률."""
    return {day(k): ALPHA + BETA * MKT[day(k)] for k in offsets}


def interior(n):
    """D-249 ~ D-31 안의 n일."""
    return list(range(-249, -249 + n))


def test_알려진_직선에서_alpha_beta를_복원한다():
    fit = fit_market_model(DAYS, D0, stock_on(range(-250, -29)), MKT)
    assert fit.model == MARKET_MODEL
    assert fit.alpha == pytest.approx(ALPHA, abs=1e-9)
    assert fit.beta == pytest.approx(BETA, abs=1e-9)


def test_유효_관측치_120이면_시장모형이다():
    assert fit_market_model(DAYS, D0, stock_on(interior(120)), MKT).model == MARKET_MODEL


def test_유효_관측치_119면_시장조정모형이다():
    fit = fit_market_model(DAYS, D0, stock_on(interior(119)), MKT)
    assert fit == (MARKET_ADJ, 0.0, 1.0)


def test_지수_수익률이_없는_날은_관측치가_아니다():
    index = dict(MKT)
    del index[day(-249)]
    assert fit_market_model(DAYS, D0, stock_on(interior(120)), index).model == MARKET_ADJ


def test_D_250은_추정_구간에_들어간다():
    stock = stock_on(interior(119) + [-250])
    assert fit_market_model(DAYS, D0, stock, MKT).model == MARKET_MODEL


def test_D_251은_추정_구간에_들어가지_않는다():
    stock = stock_on(interior(119) + [-251])
    assert fit_market_model(DAYS, D0, stock, MKT).model == MARKET_ADJ


def test_D_30은_추정_구간에_들어간다():
    stock = stock_on(interior(119) + [-30])
    assert fit_market_model(DAYS, D0, stock, MKT).model == MARKET_MODEL


def test_D_29는_추정_구간에_들어가지_않는다():
    stock = stock_on(interior(119) + [-29])
    assert fit_market_model(DAYS, D0, stock, MKT).model == MARKET_ADJ


def test_D_29_이후_값을_바꿔도_결과가_같다():
    stock = stock_on(range(-250, -29))
    base = fit_market_model(DAYS, D0, stock, MKT)
    noisy = dict(stock)
    noisy.update({day(k): 0.3 * ((-1) ** k) for k in range(-29, 21)})
    index = dict(MKT)
    index.update({day(k): -0.2 for k in range(-29, 21)})
    fit = fit_market_model(DAYS, D0, noisy, index)
    assert fit.model == base.model
    assert (fit.alpha, fit.beta) == pytest.approx((base.alpha, base.beta), abs=1e-12)


def test_달력이_D_250에_닿지_않으면_None이다():
    d0 = DAYS[249]
    assert fit_market_model(DAYS, d0, {}, MKT) is None


def test_달력이_D_250부터_있으면_None이_아니다():
    d0 = DAYS[250]
    assert fit_market_model(DAYS, d0, {}, MKT) is not None
