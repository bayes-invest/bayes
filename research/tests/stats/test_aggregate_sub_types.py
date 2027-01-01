import datetime as dt

import pytest

from stats.aggregate import aggregate, aggregate_sub_types
from stats.types import CERTAIN, CONTAMINATED, UNCERTAIN, Sample

pytestmark = pytest.mark.req("REQ-STAT-12", "REQ-STAT-15", "REQ-STAT-21")

BASE = dt.date(2022, 1, 3)
TYPE = "RIGHTS_ISSUE"


def sample(car, sub_type="THIRD_PARTY", market="KOSDAQ", confidence=CERTAIN, type_code=TYPE, excluded=None, complete=True):
    return Sample(type_code, market, BASE, excluded, complete, {0: car, 1: car, 5: car, 20: car}, sub_type, confidence)


def test_세부_유형이_다르면_따로_집계한다():
    result = aggregate_sub_types([sample(0.03), sample(0.01), sample(-0.05, "SHAREHOLDER")])
    assert result[(TYPE, "THIRD_PARTY", "ALL", 1)].sample_n == 2
    assert result[(TYPE, "THIRD_PARTY", "ALL", 1)].median_car == pytest.approx(0.02)
    assert result[(TYPE, "SHAREHOLDER", "ALL", 1)].sample_n == 1
    assert result[(TYPE, "SHAREHOLDER", "ALL", 1)].median_car == pytest.approx(-0.05)


def test_세부_유형마다_시장별과_ALL을_만든다():
    result = aggregate_sub_types([sample(0.01, market="KOSPI"), sample(0.03, market="KOSDAQ")])
    assert set(result) == {(TYPE, "THIRD_PARTY", m, w) for m in ("KOSPI", "KOSDAQ", "ALL") for w in (0, 1, 5, 20)}
    assert result[(TYPE, "THIRD_PARTY", "ALL", 5)].sample_n == 2


def test_같은_세부_유형_이름도_유형이_다르면_따로_집계한다():
    result = aggregate_sub_types([sample(0.01, "PUBLIC"), sample(0.03, "PUBLIC", type_code="CB_ISSUE")])
    assert result[(TYPE, "PUBLIC", "ALL", 0)].sample_n == 1
    assert result[("CB_ISSUE", "PUBLIC", "ALL", 0)].sample_n == 1


def test_UNCERTAIN과_상세가_없는_사건은_세부_유형_집계에서만_빠진다():
    samples = [sample(0.01), sample(0.5, confidence=UNCERTAIN), sample(0.7, None, confidence=UNCERTAIN),
               sample(0.9, None, confidence=None)]
    assert aggregate_sub_types(samples)[(TYPE, "THIRD_PARTY", "ALL", 0)].sample_n == 1
    assert {key[1] for key in aggregate_sub_types(samples)} == {"THIRD_PARTY"}
    assert aggregate(samples)[(TYPE, "ALL", 0)].sample_n == 4


def test_제외_사유가_있거나_complete가_아닌_사건은_빠진다():
    samples = [sample(0.01), sample(0.5, excluded=CONTAMINATED), sample(0.7, complete=False)]
    assert aggregate_sub_types(samples)[(TYPE, "THIRD_PARTY", "ALL", 0)].sample_n == 1


@pytest.mark.parametrize("n, visible", [(29, False), (30, True)])
def test_표본_하한은_세부_유형마다_따로_본다(n, visible):
    samples = [sample(0.001 * i) for i in range(n)] + [sample(0.01, "SHAREHOLDER") for _ in range(40)]
    assert aggregate_sub_types(samples)[(TYPE, "THIRD_PARTY", "ALL", 0)].visible is visible
