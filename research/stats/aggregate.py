"""유형별 통계 집계 (REQ-STAT-12, REQ-STAT-15 ~ 21, REQ-STAT-42)."""

import math
from collections import defaultdict
from typing import Dict, List

import numpy as np

from stats.types import CERTAIN, WINDOWS, Sample, StatRow

ALL = "ALL"
WINSOR_LOWER = 0.01
WINSOR_UPPER = 0.99
MIN_SAMPLE = 30
# REQ-STAT-42: 경계 값은 위 구간에 들어간다
BIN_EDGES = (-0.15, -0.10, -0.05, 0.0, 0.05, 0.10, 0.15)


def aggregate(samples: List[Sample]) -> Dict[tuple, StatRow]:
    """키는 (type_code, market, win). market에 ALL이 들어간다."""
    return _aggregate(samples, lambda s: (s.type_code,))


def _aggregate(samples, prefix_of):
    groups = defaultdict(list)
    for s in samples:
        # REQ-STAT-12: 제외 사유가 있거나 complete가 아닌 사건은 뺀다
        if s.excluded_reason is not None or not s.complete:
            continue
        for win in WINDOWS:
            car = s.cars.get(win)
            if car is None:
                continue
            ret = s.rets.get(win) if s.rets else None
            # REQ-STAT-15: 시장별과 ALL
            groups[prefix_of(s) + (s.market, win)].append((car, s.d0, ret))
            groups[prefix_of(s) + (ALL, win)].append((car, s.d0, ret))
    return {key: _stat(rows) for key, rows in sorted(groups.items())}


def aggregate_sub_types(samples: List[Sample]) -> Dict[tuple, StatRow]:
    """키는 (type_code, sub_type, market, win). 상세가 CERTAIN이고 세부 유형이 있는 사건만 넣는다 (PLAN-89 D3)."""
    certain = [s for s in samples if s.confidence == CERTAIN and s.sub_type is not None]
    return _aggregate(certain, lambda s: (s.type_code, s.sub_type))


def _stat(rows):
    x = np.asarray([car for car, _, _ in rows], dtype=float)
    d0s = [d0 for _, d0, _ in rows]
    n = len(x)

    # REQ-STAT-16: 1%, 99% 분위(선형 보간, PLAN-52 D3)로 자른 뒤 평균
    lo, hi = np.quantile(x, [WINSOR_LOWER, WINSOR_UPPER])
    clipped = np.clip(x, lo, hi)
    mean = float(clipped.mean())

    # REQ-STAT-19: t = 평균 / (표준편차 / sqrt(n)), 자른 값의 표본 표준편차
    std = float(clipped.std(ddof=1)) if n > 1 else None
    t_stat = mean / (std / math.sqrt(n)) if std else None

    return StatRow(
        mean_car=mean,
        median_car=float(np.median(x)),  # REQ-STAT-17: 원값
        win_rate=float((x > 0).mean()),  # REQ-STAT-18: CAR > 0
        std_car=std,
        t_stat=t_stat,
        sample_n=n,
        period_from=min(d0s),  # REQ-STAT-20
        period_to=max(d0s),
        visible=n >= MIN_SAMPLE,  # REQ-STAT-21
        car_bins=_bins(x),
        **_ret_stat([ret for _, _, ret in rows]),
    )


def _ret_stat(rets):
    """REQ-STAT-42: 실제 주가 변화. 표본이 CAR와 같아야 하므로 일부만 비어 있으면 오류다."""
    if all(r is None for r in rets):
        return {}
    if any(r is None for r in rets):
        raise ValueError("CAR가 있는데 주가 변화가 없는 사건이 있다")
    x = np.asarray(rets, dtype=float)
    lo, hi = np.quantile(x, [WINSOR_LOWER, WINSOR_UPPER])
    return {
        "mean_ret": float(np.clip(x, lo, hi).mean()),
        "median_ret": float(np.median(x)),
        "ret_win_rate": float((x > 0).mean()),
        "ret_bins": _bins(x),
    }


def _bins(x):
    """깎지 않은 값의 구간별 건수."""
    index = np.searchsorted(BIN_EDGES, x, side="right")
    return tuple(int(c) for c in np.bincount(index, minlength=len(BIN_EDGES) + 1))
