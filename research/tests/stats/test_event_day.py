import datetime as dt

import pytest

from stats.calendar import event_day
from tests.stats.fixture import KST, weekdays

pytestmark = pytest.mark.req("REQ-STAT-02", "REQ-STAT-03")

# 2026-09-14(월)부터 평일 10개, 09-23(수)은 공휴일로 뺀다
HOLIDAY = dt.date(2026, 9, 23)
DAYS = weekdays(dt.date(2026, 9, 14), 10, skip={HOLIDAY})
MON, TUE = dt.date(2026, 9, 14), dt.date(2026, 9, 15)
FRI, SAT, NEXT_MON = dt.date(2026, 9, 18), dt.date(2026, 9, 19), dt.date(2026, 9, 21)
WED_BEFORE, THU_AFTER = dt.date(2026, 9, 22), dt.date(2026, 9, 24)


def kst(d, hour, minute):
    return dt.datetime(d.year, d.month, d.day, hour, minute, tzinfo=KST)


class TestRealtime:
    def test_거래일_15시29분_수집은_그날이다(self):
        assert event_day(DAYS, kst(MON, 15, 29), MON) == MON

    def test_거래일_15시30분_수집은_다음_거래일이다(self):
        assert event_day(DAYS, kst(MON, 15, 30), MON) == TUE

    def test_금요일_장후_수집은_다음_주_월요일이다(self):
        assert event_day(DAYS, kst(FRI, 18, 0), FRI) == NEXT_MON

    def test_토요일_수집은_다음_거래일이다(self):
        assert event_day(DAYS, kst(SAT, 10, 0), SAT) == NEXT_MON

    def test_평일_공휴일_장중_수집은_다음_거래일이다(self):
        assert event_day(DAYS, kst(HOLIDAY, 10, 0), HOLIDAY) == THU_AFTER

    def test_수집_시각은_KST로_바꿔_판정한다(self):
        # 06:29Z = 15:29 KST, 06:30Z = 15:30 KST
        assert event_day(DAYS, dt.datetime(2026, 9, 14, 6, 29, tzinfo=dt.timezone.utc), MON) == MON
        assert event_day(DAYS, dt.datetime(2026, 9, 14, 6, 30, tzinfo=dt.timezone.utc), MON) == TUE

    def test_달력이_다음_거래일까지_없으면_None이다(self):
        last = DAYS[-1]
        assert event_day(DAYS, kst(last, 15, 30), last) is None


class TestBackfill:
    def test_접수일이_거래일이면_그날이다(self):
        assert event_day(DAYS, None, MON) == MON

    def test_접수일이_주말이면_다음_거래일이다(self):
        assert event_day(DAYS, None, SAT) == NEXT_MON

    def test_접수일이_평일_공휴일이면_다음_거래일이다(self):
        assert event_day(DAYS, None, HOLIDAY) == THU_AFTER

    def test_접수일이_공휴일_전날이어도_거래일이면_그날이다(self):
        assert event_day(DAYS, None, WED_BEFORE) == WED_BEFORE

    def test_접수일이_달력_마지막_날이면_그날이다(self):
        assert event_day(DAYS, None, DAYS[-1]) == DAYS[-1]

    def test_접수일이_달력보다_뒤면_None이다(self):
        assert event_day(DAYS, None, DAYS[-1] + dt.timedelta(days=1)) is None
