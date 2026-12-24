import datetime as dt

import pytest

from gate1.profile import ProfileSample, event_ar, filing_day_d0, next_day_d0, profile
from stats.types import CONTAMINATED, MARKET_MODEL, Fit
from tests.stats.fixture import weekdays

pytestmark = pytest.mark.req("REQ-GATE-07")

DAYS = weekdays(dt.date(2024, 1, 2), 40)
D0_INDEX = 20
D0 = DAYS[D0_INDEX]
FIT = Fit(MARKET_MODEL, 0.001, 1.2)


def returns(scale):
    return {d: scale * (i % 7 - 3) for i, d in enumerate(DAYS)}


STOCK = returns(0.01)
MARKET = returns(0.004)


def ps(ar, type_code="BUYBACK", excluded=None, complete=True):
    return ProfileSample(type_code, excluded, complete, ar)


class Test사건_AR:

    def test_거래일_차이별로_시장모형_AR을_구한다(self):
        ar = event_ar(DAYS, D0, FIT, STOCK, MARKET)
        assert set(ar) == set(range(-5, 6))
        for offset in range(-5, 6):
            d = DAYS[D0_INDEX + offset]
            assert ar[offset] == pytest.approx(STOCK[d] - (0.001 + 1.2 * MARKET[d]), abs=1e-12)

    def test_수익률이_없는_날은_그날만_None이다(self):
        stock = dict(STOCK)
        stock[DAYS[D0_INDEX - 1]] = None
        ar = event_ar(DAYS, D0, FIT, stock, MARKET)
        assert ar[-1] is None
        assert ar[0] is not None and ar[-2] is not None

    def test_달력_밖의_날은_None이다(self):
        ar = event_ar(DAYS, DAYS[-3], FIT, STOCK, MARKET)
        assert ar[2] is not None
        assert ar[3] is None and ar[5] is None


class Test프로필:

    def test_유형과_거래일_차이별로_평균과_중앙값을_구한다(self):
        result = profile([ps({-1: 0.01, 0: 0.05}), ps({-1: 0.03, 0: 0.01}), ps({-1: 0.08, 0: 0.03})])
        assert result[("BUYBACK", -1)].mean_ar == pytest.approx(0.04)
        assert result[("BUYBACK", -1)].median_ar == pytest.approx(0.03)
        assert result[("BUYBACK", 0)].mean_ar == pytest.approx(0.03)
        assert result[("BUYBACK", 0)].n == 3

    def test_제외_사유가_있거나_complete가_아닌_사건은_빠진다(self):
        result = profile([ps({0: 0.01}), ps({0: 0.5}, excluded=CONTAMINATED), ps({0: 0.7}, complete=False)])
        assert result[("BUYBACK", 0)].n == 1
        assert result[("BUYBACK", 0)].mean_ar == pytest.approx(0.01)

    def test_그날_AR이_없는_사건은_그날만_빠진다(self):
        result = profile([ps({-1: 0.01, 0: 0.02}), ps({-1: None, 0: 0.04})])
        assert result[("BUYBACK", -1)].n == 1
        assert result[("BUYBACK", 0)].n == 2

    def test_유형이_다르면_다른_키다(self):
        result = profile([ps({0: 0.01}, "BUYBACK"), ps({0: -0.02}, "RIGHTS_ISSUE")])
        assert result[("BUYBACK", 0)].mean_ar == pytest.approx(0.01)
        assert result[("RIGHTS_ISSUE", 0)].mean_ar == pytest.approx(-0.02)


class Test접수일_D0_후보:

    def test_접수일이_거래일이면_접수일이다(self):
        assert filing_day_d0(DAYS, DAYS[10]) == DAYS[10]

    def test_접수일이_휴일이면_다음_거래일이다(self):
        saturday = dt.date(2024, 1, 6)
        assert filing_day_d0(DAYS, saturday) == dt.date(2024, 1, 8)

    def test_달력이_그_날까지_없으면_None이다(self):
        assert filing_day_d0(DAYS, DAYS[-1] + dt.timedelta(days=3)) is None

    def test_접수일_D0의_AR은_다음_거래일_D0의_AR보다_하루_당겨진다(self):
        filing = filing_day_d0(DAYS, DAYS[D0_INDEX])
        backfill = DAYS[D0_INDEX + 1]
        early = event_ar(DAYS, filing, FIT, STOCK, MARKET)
        late = event_ar(DAYS, backfill, FIT, STOCK, MARKET)
        for offset in range(-4, 6):
            assert early[offset] == pytest.approx(late[offset - 1], abs=1e-12)


class Test다음_거래일_D0_후보:
    """#57 전의 규칙. 후보 (a), (c)가 비교용으로 계속 쓴다."""

    def test_접수일이_거래일이면_다음_거래일이다(self):
        assert next_day_d0(DAYS, DAYS[10]) == DAYS[11]

    def test_접수일이_휴일이면_다음_거래일이다(self):
        saturday = dt.date(2024, 1, 6)
        assert next_day_d0(DAYS, saturday) == dt.date(2024, 1, 8)

    def test_접수일이_달력_마지막_날이면_None이다(self):
        assert next_day_d0(DAYS, DAYS[-1]) is None
