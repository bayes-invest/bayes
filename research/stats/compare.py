"""Python 결과와 Java 결과 비교 (REQ-STAT-36, PLAN-52 D4)."""

from typing import Dict, Iterable, List, NamedTuple, Optional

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
    """판정 대상은 expected 키 전체와 어느 한쪽에서든 visible인 키(D4). 한쪽에 없는 키는 실패다. 대상이 없으면 실패다."""
    keys = sorted(set(expected) | {k for k in set(py) | set(java)
                                   if (k in py and py[k].visible) or (k in java and java[k].visible)})
    rows = []
    for key in keys:
        p, j = py.get(key), java.get(key)
        if p is None or j is None:
            rows.append(StatDiff(key, p and p.mean_car, j and j.mean_car, None, False))
            continue
        diff = abs(p.mean_car - j.mean_car)
        rows.append(StatDiff(key, p.mean_car, j.mean_car, diff, diff <= TOLERANCE))
    return StatReport(rows, bool(rows) and all(r.ok for r in rows))
