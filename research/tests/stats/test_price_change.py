import datetime as dt

import pytest

from stats.aggregate import aggregate
from stats.cars import compute_event
from stats.compare import compare_price_change
from stats.types import Sample, StatRow
from tests.stats.fixture import bars_from_returns, closes_from_returns, index_returns, weekdays

pytestmark = pytest.mark.req("REQ-STAT-41", "REQ-STAT-42", "REQ-STAT-36")

DAYS = weekdays(dt.date(2021, 1, 4), 320)
I0 = 280
INDEX = {"KOSPI": closes_from_returns(DAYS, index_returns(DAYS)), "KOSDAQ": closes_from_returns(DAYS, index_returns(DAYS))}
BELOW = 1e-9
EDGES = (-0.15, -0.10, -0.05, 0.0, 0.05, 0.10, 0.15)


def event(moves, index=INDEX, halted=None):
    """사건일 기준 offset의 수익률만 주고 나머지 날은 0이다."""
    returns = {d: moves.get(i - I0, 0.0) for i, d in enumerate(DAYS) if i > 0}
    bars = [b for b in bars_from_returns(DAYS, returns) if halted is None or b.trade_date != DAYS[I0 + halted]]
    return compute_event(DAYS, DAYS[I0], bars, index)


def stat(rets, cars=None):
    cars = cars or [0.01] * len(rets)
    samples = [Sample("BUYBACK", "KOSPI", dt.date(2022, 1, 3), None, True, {0: c}, rets={0: r}) for c, r in zip(cars, rets)]
    return aggregate(samples)[("BUYBACK", "KOSPI", 0)]


def test_더하지_않고_곱하고_전날과_창_다음_날은_넣지_않는다():
    rets = event({-1: 0.2, 0: 0.10, 1: -0.10, 6: 0.2}).rets
    assert rets[0] == pytest.approx(0.10, abs=1e-9)
    assert rets[1] == pytest.approx(-0.01, abs=1e-9)
    assert rets[5] == pytest.approx(-0.01, abs=1e-9)
    assert rets[20] == pytest.approx(0.99 * 1.2 - 1, abs=1e-9)


def test_제자리로_돌아온_종목은_정확히_0이다():
    assert event({0: 0.01, 1: -1 / 101}).rets[5] == 0.0


def test_정지일이_있으면_CAR와_함께_비운다():
    result = event({0: 0.02}, halted=3)
    assert result.rets[1] == pytest.approx(0.02, abs=1e-9)
    assert (result.cars[(0, 5)], result.rets[5]) == (None, None)


def test_지수가_없는_날이_있으면_종목_시세가_있어도_비운다():
    index = {m: {d: c for d, c in closes.items() if d != DAYS[I0 + 3]} for m, closes in INDEX.items()}
    result = event({0: 0.02}, index=index)
    assert (result.cars[(0, 5)], result.rets[5]) == (None, None)


def test_경계_값은_위_구간에_바로_아래_값은_아래_구간에_들어간다():
    row = stat([e for edge in EDGES for e in (edge, edge - BELOW)])
    assert row.ret_bins == (1, 2, 2, 2, 2, 2, 2, 1)
    assert sum(row.ret_bins) == row.sample_n == 14


def test_변동_0은_0보다_큰_비율에서_빠진다():
    row = stat([0.0, 0.02, -0.02, 0.07])
    assert row.ret_win_rate == pytest.approx(0.5)
    assert row.ret_bins == (0, 0, 0, 1, 2, 1, 0, 0)


def test_CAR가_있는데_주가_변화가_없으면_오류다():
    with pytest.raises(ValueError):
        stat([0.01, None])


def test_구간별_건수가_한_건이라도_다르면_실패다():
    a = stat([0.01] * 30)
    b = a._replace(ret_bins=(0, 0, 0, 1, 29, 0, 0, 0))
    key = ("BUYBACK", "ALL", 0)
    assert isinstance(a, StatRow)
    assert compare_price_change({key: a}, {key: a}).passed is True
    assert compare_price_change({key: a}, {key: b}).passed is False


def test_평균_차이가_허용_범위를_넘으면_실패다():
    a = stat([0.01] * 30)
    key = ("BUYBACK", "ALL", 0)
    assert compare_price_change({key: a}, {key: a._replace(mean_ret=a.mean_ret + 0.000999)}).passed is True
    assert compare_price_change({key: a}, {key: a._replace(mean_ret=a.mean_ret + 0.001001)}).passed is False
