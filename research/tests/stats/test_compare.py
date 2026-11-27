import datetime as dt

import pytest

from stats.compare import compare_type_stat
from stats.types import StatRow

pytestmark = pytest.mark.req("REQ-STAT-36")

KEY = ("BUYBACK", "ALL", 0)
OTHER = ("CB_ISSUE", "ALL", 0)


def stat(mean, visible=True):
    return StatRow(mean, mean, 0.5, 0.01, 1.0, 30 if visible else 29, dt.date(2022, 1, 3), dt.date(2026, 1, 2), visible)


def test_차이가_0_0999퍼센트포인트면_통과한다():
    report = compare_type_stat({KEY: stat(0.020999)}, {KEY: stat(0.02)})
    assert report.passed is True
    assert report.rows[0].diff == pytest.approx(0.000999)


def test_차이가_0_1001퍼센트포인트면_실패한다():
    report = compare_type_stat({KEY: stat(0.021001)}, {KEY: stat(0.02)})
    assert report.passed is False


def test_Python에만_있는_visible_키는_실패다():
    report = compare_type_stat({KEY: stat(0.02), OTHER: stat(0.01)}, {KEY: stat(0.02)})
    assert report.passed is False
    assert [r.key for r in report.rows if not r.ok] == [OTHER]


def test_Java에만_있는_visible_키는_실패다():
    report = compare_type_stat({KEY: stat(0.02)}, {KEY: stat(0.02), OTHER: stat(0.01)})
    assert report.passed is False


def test_판정할_키가_없으면_실패다():
    assert compare_type_stat({}, {}).passed is False


def test_기대_키가_양쪽에서_함께_빠지면_실패다():
    report = compare_type_stat({KEY: stat(0.02)}, {KEY: stat(0.02)}, expected=[KEY, OTHER])
    assert report.passed is False
    assert [r.key for r in report.rows if not r.ok] == [OTHER]


def test_기대_키가_visible이_아니어도_판정한다():
    report = compare_type_stat({KEY: stat(0.02, visible=False)}, {KEY: stat(0.03, visible=False)}, expected=[KEY])
    assert report.passed is False


def test_양쪽_모두_visible이_아닌_키는_판정하지_않는다():
    report = compare_type_stat({KEY: stat(0.02), OTHER: stat(0.5, visible=False)},
                               {KEY: stat(0.02), OTHER: stat(0.01, visible=False)})
    assert report.passed is True
    assert [r.key for r in report.rows] == [KEY]
