import datetime as dt

import pytest

from stats.cars import compute_event
from stats.types import MARKET_ADJ, MARKET_MODEL, NO_ESTIMATION, NO_PRICE, Bar
from tests.stats.fixture import bars_from_returns, closes_from_returns, index_returns, weekdays

pytestmark = pytest.mark.req("REQ-STAT-06", "REQ-STAT-09", "REQ-STAT-10", "REQ-STAT-14", "REQ-STAT-40")

DAYS = weekdays(dt.date(2021, 1, 4), 320)
I0 = 280
D0 = DAYS[I0]
ALPHA, BETA = 0.0005, 1.2
KOSPI_RET = index_returns(DAYS)
KOSDAQ_RET = index_returns(DAYS, scale=0.02, phase=1.3)
INDEX = {"KOSPI": closes_from_returns(DAYS, KOSPI_RET), "KOSDAQ": closes_from_returns(DAYS, KOSDAQ_RET)}

# 사건 구간 초과수익률: D-1 0.002, D0 0.01, D+1 0.02, D+2 ~ D+20 0.001
AR = {-1: 0.002, 0: 0.01, 1: 0.02}
AR.update({k: 0.001 for k in range(2, 21)})
EXPECTED = {
    (0, 0): 0.01,
    (0, 1): 0.03,
    (0, 5): 0.03 + 4 * 0.001,
    (0, 20): 0.03 + 19 * 0.001,
}
EXPECTED.update({(-1, k): v + 0.002 for (_, k), v in list(EXPECTED.items())})


def day(offset, i0=I0):
    return DAYS[i0 + offset]


def stock_returns(index_ret=KOSPI_RET, i0=I0):
    return {d: ALPHA + BETA * index_ret[d] + AR.get(i - i0, 0.0) for i, d in enumerate(DAYS) if i > 0}


def bars(market="KOSPI", index_ret=KOSPI_RET, i0=I0):
    return bars_from_returns(DAYS, stock_returns(index_ret, i0), market=market)


def replace(bars_, d, **fields):
    return [b._replace(**fields) if b.trade_date == d else b for b in bars_]


def drop(bars_, d):
    return [b for b in bars_ if b.trade_date != d]


def assert_cars(cars, expected):
    for key, value in expected.items():
        if value is None:
            assert cars[key] is None, key
        else:
            assert cars[key] == pytest.approx(value, abs=1e-9), key


def test_창별_CAR는_초과수익률의_합이다():
    result = compute_event(DAYS, D0, bars(), INDEX)
    assert (result.market, result.model, result.excluded_reason, result.complete) == ("KOSPI", MARKET_MODEL, None, True)
    assert_cars(result.cars, EXPECTED)


def test_코스닥_종목은_코스닥_지수를_쓴다():
    result = compute_event(DAYS, D0, bars("KOSDAQ", KOSDAQ_RET), INDEX)
    assert result.market == "KOSDAQ"
    assert_cars(result.cars, EXPECTED)


def test_D_3이_거래정지면_그_날을_포함한_창만_None이다():
    result = compute_event(DAYS, D0, replace(bars(), day(3), volume=0), INDEX)
    assert_cars(result.cars, {
        (0, 0): EXPECTED[(0, 0)], (0, 1): EXPECTED[(0, 1)], (0, 5): None, (0, 20): None,
        (-1, 0): EXPECTED[(-1, 0)], (-1, 1): EXPECTED[(-1, 1)], (-1, 5): None, (-1, 20): None,
    })


def test_창_도중_종목_행이_없으면_그_창만_None이다():
    # D+6부터 행이 없다(폐지)
    delisted = [b for b in bars() if b.trade_date < day(6)]
    result = compute_event(DAYS, D0, delisted, INDEX)
    assert result.excluded_reason is None
    assert_cars(result.cars, {(0, 5): EXPECTED[(0, 5)], (0, 20): None})


def test_D_1_수익률이_없으면_CAR_m1만_None이다():
    result = compute_event(DAYS, D0, replace(bars(), day(-1), volume=0), INDEX)
    assert_cars(result.cars, {(0, 0): EXPECTED[(0, 0)], (-1, 0): None, (-1, 20): None})


def test_D0_행이_없으면_NO_PRICE다():
    result = compute_event(DAYS, D0, drop(bars(), D0), INDEX)
    assert (result.excluded_reason, result.market) == (NO_PRICE, None)


def test_추정_구간_중_코스닥에서_유가로_옮긴_종목은_전_구간_코스피_지수를_쓴다():
    moved = [b._replace(market="KOSDAQ") if b.trade_date < DAYS[200] else b for b in bars()]
    result = compute_event(DAYS, D0, moved, INDEX)
    assert (result.market, result.model) == ("KOSPI", MARKET_MODEL)
    assert_cars(result.cars, EXPECTED)


def test_상장이_짧아_관측치가_부족하면_시장조정모형이다():
    # 추정 구간(D-250 ~ D-30) 끝 30일만 행이 있다
    short = [b for b in bars() if b.trade_date >= day(-60)]
    result = compute_event(DAYS, D0, short, INDEX)
    assert result.model == MARKET_ADJ
    expected_ar0 = ALPHA + (BETA - 1) * KOSPI_RET[D0] + AR[0]
    assert result.cars[(0, 0)] == pytest.approx(expected_ar0, abs=1e-9)


def test_D_20이_달력_마지막_날이면_complete다():
    i0 = len(DAYS) - 21
    result = compute_event(DAYS, DAYS[i0], bars(i0=i0), INDEX)
    assert result.complete is True
    assert_cars(result.cars, {(0, 20): EXPECTED[(0, 20)]})


def test_D_20이_달력에_없으면_complete가_아니고_그_창은_None이다():
    i0 = len(DAYS) - 20
    result = compute_event(DAYS, DAYS[i0], bars(i0=i0), INDEX)
    assert result.complete is False
    assert_cars(result.cars, {(0, 5): EXPECTED[(0, 5)], (0, 20): None})


def test_달력이_D_250에_닿지_않으면_NO_ESTIMATION이다():
    result = compute_event(DAYS, DAYS[249], bars(i0=249), INDEX)
    assert result.excluded_reason == NO_ESTIMATION


def test_달력이_D_250부터_있으면_NO_ESTIMATION이_아니다():
    result = compute_event(DAYS, DAYS[250], bars(i0=250), INDEX)
    assert result.excluded_reason is None
