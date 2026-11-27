import datetime as dt
import math

import pytest

from stats.aggregate import aggregate
from stats.types import CONTAMINATED, Sample

pytestmark = pytest.mark.req(
    "REQ-STAT-12", "REQ-STAT-15", "REQ-STAT-16", "REQ-STAT-17", "REQ-STAT-18",
    "REQ-STAT-19", "REQ-STAT-20", "REQ-STAT-21",
)

BASE = dt.date(2022, 1, 3)


def sample(car0, market="KOSPI", type_code="BUYBACK", offset=0, excluded=None, complete=True, cars=None):
    return Sample(type_code, market, BASE + dt.timedelta(days=offset), excluded, complete,
                  cars if cars is not None else {0: car0, 1: car0, 5: car0, 20: car0})


def row(result, market="KOSPI", win=0, type_code="BUYBACK"):
    return result[(type_code, market, win)]


def test_평균은_1퍼센트_99퍼센트_분위로_자른_값의_평균이다():
    # 1 ~ 99와 1000. 선형 보간 분위(D3): 1% = 1.99, 99% = 99 + 0.01 * 901 = 108.01
    # 자른 합 = 4950 - 1 + 1.99 + 108.01 = 5059
    result = aggregate([sample(float(v)) for v in list(range(1, 100)) + [1000]])
    assert row(result).mean_car == pytest.approx(50.59, abs=1e-9)


def test_중앙값은_자르지_않은_값의_중앙값이다():
    result = aggregate([sample(float(v)) for v in list(range(1, 100)) + [1000]])
    assert row(result).median_car == pytest.approx(50.5, abs=1e-9)


def test_승률은_CAR가_0보다_큰_비율이고_0은_승이_아니다():
    result = aggregate([sample(v) for v in (0.0, 0.01, -0.01, 0.02)])
    assert row(result).win_rate == pytest.approx(0.5)


def test_t값은_자른_값의_평균을_표준오차로_나눈_값이다():
    # [0.01, 0.02, 0.03] → 자른 값 [0.0102, 0.02, 0.0298], 평균 0.02, 표본 표준편차 0.0098
    r = row(aggregate([sample(v) for v in (0.01, 0.02, 0.03)]))
    assert r.mean_car == pytest.approx(0.02, abs=1e-12)
    assert r.std_car == pytest.approx(0.0098, abs=1e-12)
    assert r.t_stat == pytest.approx(0.02 / (0.0098 / math.sqrt(3)), abs=1e-9)


def test_표본_1건이면_표준편차와_t값이_없다():
    r = row(aggregate([sample(0.01)]))
    assert (r.std_car, r.t_stat) == (None, None)


def test_표본_29건이면_노출하지_않는다():
    assert row(aggregate([sample(0.01 * i) for i in range(29)])).visible is False


def test_표본_30건이면_노출한다():
    assert row(aggregate([sample(0.01 * i) for i in range(30)])).visible is True


def test_ALL은_코스피와_코스닥을_합친다():
    samples = [sample(0.01, "KOSPI"), sample(0.03, "KOSDAQ"), sample(0.05, "KOSDAQ")]
    result = aggregate(samples)
    assert row(result, "KOSPI").sample_n == 1
    assert row(result, "KOSDAQ").sample_n == 2
    assert row(result, "ALL").sample_n == 3
    assert row(result, "ALL").median_car == pytest.approx(0.03)


def test_기간은_표본_D0의_최소와_최대다():
    r = row(aggregate([sample(0.01, offset=10), sample(0.02, offset=0), sample(0.03, offset=5)]))
    assert (r.period_from, r.period_to) == (BASE, BASE + dt.timedelta(days=10))


def test_제외_사유가_있거나_complete가_아닌_사건은_빠진다():
    samples = [sample(0.01), sample(0.5, excluded=CONTAMINATED), sample(0.7, complete=False)]
    assert row(aggregate(samples)).sample_n == 1


def test_창_값이_None인_사건은_그_창에서만_빠진다():
    samples = [sample(0.01), sample(None, cars={0: 0.02, 1: 0.02, 5: None, 20: None})]
    result = aggregate(samples)
    assert row(result, win=0).sample_n == 2
    assert row(result, win=5).sample_n == 1


def test_유형과_창이_다르면_다른_키다():
    result = aggregate([sample(0.01, type_code="BUYBACK"), sample(0.02, type_code="CB_ISSUE")])
    assert set(result) == {
        (t, m, w) for t in ("BUYBACK", "CB_ISSUE") for m in ("KOSPI", "ALL") for w in (0, 1, 5, 20)
    }
