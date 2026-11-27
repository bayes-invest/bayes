import datetime as dt

import pytest

from stats.screening import screen
from stats.types import CONTAMINATED, DUPLICATE, Event
from tests.stats.fixture import weekdays

pytestmark = pytest.mark.req("REQ-STAT-11", "REQ-STAT-14")

DAYS = weekdays(dt.date(2021, 1, 4), 100)
I0 = 50


def day(offset):
    return DAYS[I0 + offset]


def event(rcept_no, type_code="BUYBACK", offset=0, correction=False, important=True):
    return Event(rcept_no, "005930", type_code, day(offset), correction, important)


TARGET = event("20210315000100")


def other(offset, **kwargs):
    kwargs.setdefault("type_code", "CB_ISSUE")
    return event("20210315000200", offset=offset, **kwargs)


class TestContamination:
    @pytest.mark.parametrize("offset", [-5, 20, 0, 3])
    def test_D_5부터_D_20까지_다른_중요_공시가_있으면_오염이다(self, offset):
        assert screen(TARGET, [TARGET, other(offset)], DAYS) == CONTAMINATED

    @pytest.mark.parametrize("offset", [-6, 21])
    def test_구간_밖의_중요_공시는_오염이_아니다(self, offset):
        assert screen(TARGET, [TARGET, other(offset)], DAYS) is None

    def test_자기_자신만_있으면_오염이_아니다(self):
        assert screen(TARGET, [TARGET], DAYS) is None

    def test_정정_공시는_오염원이_아니다(self):
        assert screen(TARGET, [TARGET, other(1, correction=True)], DAYS) is None

    def test_중요_공시가_아닌_공시는_오염원이_아니다(self):
        assert screen(TARGET, [TARGET, other(1, type_code="MAJOR_STAKE", important=False)], DAYS) is None

    def test_같은_유형이라도_D0가_다르면_오염이다(self):
        assert screen(TARGET, [TARGET, other(3, type_code="BUYBACK")], DAYS) == CONTAMINATED

    def test_중요_공시가_아닌_사건도_중요_공시에_오염된다(self):
        target = event("20210315000100", type_code="MAJOR_STAKE", important=False)
        assert screen(target, [target, other(2)], DAYS) == CONTAMINATED


class TestDuplicate:
    EARLY = event("20210315000050")
    LATE = event("20210315000300")

    def test_같은_유형_같은_D0에_접수번호가_앞선_공시가_있으면_중복이다(self):
        assert screen(TARGET, [self.EARLY, TARGET], DAYS) == DUPLICATE

    def test_접수번호가_가장_앞선_공시는_중복도_오염도_아니다(self):
        assert screen(TARGET, [TARGET, self.LATE], DAYS) is None

    def test_앞선_공시가_정정이면_중복이_아니다(self):
        early_correction = event("20210315000050", correction=True)
        assert screen(TARGET, [early_correction, TARGET], DAYS) is None

    def test_중요_공시가_아닌_유형도_중복을_가린다(self):
        target = event("20210315000100", type_code="MAJOR_STAKE", important=False)
        early = event("20210315000050", type_code="MAJOR_STAKE", important=False)
        assert screen(target, [early, target], DAYS) == DUPLICATE
