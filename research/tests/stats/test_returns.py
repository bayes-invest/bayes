import datetime as dt

import pytest

from stats.returns import daily_returns
from stats.types import Bar
from tests.stats.fixture import weekdays

pytestmark = pytest.mark.req("REQ-STAT-37", "REQ-STAT-39", "REQ-STAT-10")

DAYS = weekdays(dt.date(2021, 1, 4), 5)
D1, D2, D3 = DAYS[0], DAYS[1], DAYS[2]


def bar(d, close, change, volume=100):
    return Bar(d, "KOSPI", close, change, volume)


def test_종가를_기준가로_나눈다():
    ret = daily_returns(DAYS, [bar(D1, 10000, 0), bar(D2, 10500, 500)])
    assert ret[D2] == pytest.approx(0.05, abs=1e-12)


def test_상장_첫날은_직전_행이_없어_None이다():
    ret = daily_returns(DAYS, [bar(D2, 10000, 1000)])
    assert ret[D2] is None


def test_직전_거래일_행이_빠졌으면_None이다():
    # D1 행은 있지만 직전 거래일 D2 행이 없다
    ret = daily_returns(DAYS, [bar(D1, 10000, 0), bar(D3, 10500, 500)])
    assert ret[D3] is None


def test_기준가가_직전_종가와_다르고_직전_거래량이_0이면_None이다():
    # 정지 뒤 재상장: 기준가 18000(= 18000 - 0) != 직전 종가 10000
    ret = daily_returns(DAYS, [bar(D1, 10000, 0, volume=0), bar(D2, 18000, 0)])
    assert ret[D2] is None


def test_기준가가_직전_종가와_달라도_직전_거래량이_있으면_기준가로_계산한다():
    # 권리락: 직전 종가 10000, 이론 기준가 8400, 종가 8000
    ret = daily_returns(DAYS, [bar(D1, 10000, 0), bar(D2, 8000, -400)])
    assert ret[D2] == pytest.approx(8000 / 8400 - 1, abs=1e-12)


def test_기준가가_직전_종가와_같으면_직전_거래량이_0이어도_값이다():
    ret = daily_returns(DAYS, [bar(D1, 10000, 0, volume=0), bar(D2, 10200, 200)])
    assert ret[D2] == pytest.approx(0.02, abs=1e-12)


def test_거래정지일은_None이다():
    ret = daily_returns(DAYS, [bar(D1, 10000, 0), bar(D2, 10000, 0, volume=0)])
    assert ret[D2] is None
