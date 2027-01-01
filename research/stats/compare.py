"""Python 결과와 Java 결과 비교 (REQ-STAT-36, PLAN-52 D4)."""

from typing import Dict, Iterable, List, NamedTuple, Optional

# 중앙값과 비율은 깎거나 더하지 않는 값이라 부동소수 오차만 허용한다
EXACT = 1e-9
# REQ-STAT-36: CAR 평균 차이 0.1%p 이내. CAR는 비율 값(0.01 = 1%)이다
TOLERANCE = 0.001


class StatDiff(NamedTuple):
    key: tuple
    py_mean: Optional[float]
    java_mean: Optional[float]
    diff: Optional[float]
    ok: bool


class StatReport(NamedTuple):
    rows: List[StatDiff]
    passed: bool


def compare_type_stat(
    py: Dict[tuple, "StatRow"],
    java: Dict[tuple, "StatRow"],
    expected: Iterable[tuple] = (),
) -> StatReport:
    """CAR 평균을 비교한다. 판정 대상은 expected 키 전체와 어느 한쪽에서든 visible인 키(D4). 한쪽에 없는 키는 실패다.
    대상이 없으면 실패다."""
    return _compare(py, java, expected, "mean_car", lambda p, j: True)


def compare_price_change(
    py: Dict[tuple, "StatRow"],
    java: Dict[tuple, "StatRow"],
    expected: Iterable[tuple] = (),
) -> StatReport:
    """실제 주가 변화 평균을 비교하고, 중앙값, 0보다 큰 비율, 두 값의 구간별 건수, 표본 수가 같은지도 본다 (REQ-STAT-42)."""
    return _compare(py, java, expected, "mean_ret", _same_price_change)


def _same_price_change(p, j):
    return (abs(p.median_ret - j.median_ret) <= EXACT and abs(p.ret_win_rate - j.ret_win_rate) <= EXACT
            and p.ret_bins == j.ret_bins and p.car_bins == j.car_bins
            and sum(p.ret_bins) == sum(p.car_bins) == p.sample_n == j.sample_n)


def _compare(py, java, expected, mean, same):
    keys = sorted(set(expected) | {k for k in set(py) | set(java)
                                   if (k in py and py[k].visible) or (k in java and java[k].visible)})
    rows = []
    for key in keys:
        p, j = py.get(key), java.get(key)
        if p is None or j is None:
            rows.append(StatDiff(key, p and getattr(p, mean), j and getattr(j, mean), None, False))
            continue
        a, b = getattr(p, mean), getattr(j, mean)
        diff = abs(a - b)
        rows.append(StatDiff(key, a, b, diff, diff <= TOLERANCE and same(p, j)))
    return StatReport(rows, bool(rows) and all(r.ok for r in rows))
