import datetime as dt

import pytest

from gate1.gates import sample_gate, sign_gate
from stats.types import StatRow

BASE = dt.date(2022, 1, 3)


def stat(n):
    return StatRow(0.01, 0.0, 0.5, 0.02, 1.0, n, BASE, BASE, n >= 30)


def all5(type_to_n):
    return {(t, "ALL", 5): stat(n) for t, n in type_to_n.items()}


@pytest.mark.req("REQ-GATE-09")
class Test표본_게이트:

    def test_ALL_5일_창_표본이_30건이면_통과_유형이다(self):
        assert sample_gate(all5({"BUYBACK": 30})).types == ["BUYBACK"]

    def test_ALL_5일_창_표본이_29건이면_통과_유형이_아니다(self):
        assert sample_gate(all5({"BUYBACK": 29})).types == []

    def test_5일이_아닌_창의_표본은_보지_않는다(self):
        stats = {("BUYBACK", "ALL", 20): stat(100), ("BUYBACK", "ALL", 5): stat(29)}
        assert sample_gate(stats).types == []

    def test_ALL_행이_없으면_시장별_표본이_많아도_통과_유형이_아니다(self):
        assert sample_gate({("BUYBACK", "KOSDAQ", 5): stat(100)}).types == []

    def test_통과_유형이_4개면_게이트를_통과한다(self):
        result = sample_gate(all5({"BUYBACK": 30, "CB_ISSUE": 40, "RIGHTS_ISSUE": 50, "BONUS_ISSUE": 31,
                                   "STOCK_CANCEL": 29}))
        assert result.passed is True
        assert sorted(result.types) == ["BONUS_ISSUE", "BUYBACK", "CB_ISSUE", "RIGHTS_ISSUE"]

    def test_통과_유형이_3개면_게이트를_통과하지_못한다(self):
        result = sample_gate(all5({"BUYBACK": 30, "CB_ISSUE": 40, "RIGHTS_ISSUE": 50, "BONUS_ISSUE": 29}))
        assert result.passed is False


@pytest.mark.req("REQ-GATE-07")
class Test부호_게이트:

    def test_부호가_같은_유형이_3개면_게이트를_통과한다(self):
        ours = {"BUYBACK": 0.02, "BONUS_ISSUE": 0.03, "RIGHTS_ISSUE": -0.01, "CB_ISSUE": 0.01}
        literature = {"BUYBACK": 1, "BONUS_ISSUE": 1, "RIGHTS_ISSUE": -1, "CB_ISSUE": -1}
        result = sign_gate(ours, literature)
        assert result.passed is True
        assert sorted(result.types) == ["BONUS_ISSUE", "BUYBACK", "RIGHTS_ISSUE"]

    def test_부호가_같은_유형이_2개면_게이트를_통과하지_못한다(self):
        ours = {"BUYBACK": 0.02, "BONUS_ISSUE": 0.03, "RIGHTS_ISSUE": 0.01}
        literature = {"BUYBACK": 1, "BONUS_ISSUE": 1, "RIGHTS_ISSUE": -1}
        assert sign_gate(ours, literature).passed is False

    def test_평균이_정확히_0이면_부호가_같다고_보지_않는다(self):
        assert sign_gate({"SUPPLY_CONTRACT": 0.0}, {"SUPPLY_CONTRACT": 1}).types == []
        assert sign_gate({"SUPPLY_CONTRACT": 0.0}, {"SUPPLY_CONTRACT": -1}).types == []

    def test_선행_연구가_없는_유형은_세지_않는다(self):
        assert sign_gate({"MAJOR_STAKE": 0.01}, {}).types == []
