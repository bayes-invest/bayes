"""유형별 통계 집계 (REQ-STAT-12, REQ-STAT-15 ~ 21)."""

import math
from collections import defaultdict
from typing import Dict, List

import numpy as np

from stats.types import CERTAIN, WINDOWS, Sample, StatRow

ALL = "ALL"
WINSOR_LOWER = 0.01
WINSOR_UPPER = 0.99
MIN_SAMPLE = 30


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
            # REQ-STAT-15: 시장별과 ALL
            groups[prefix_of(s) + (s.market, win)].append((car, s.d0))
            groups[prefix_of(s) + (ALL, win)].append((car, s.d0))
    return {key: _stat(rows) for key, rows in sorted(groups.items())}


def aggregate_sub_types(samples: List[Sample]) -> Dict[tuple, StatRow]:
    """키는 (type_code, sub_type, market, win). 상세가 CERTAIN이고 세부 유형이 있는 사건만 넣는다 (PLAN-89 D3)."""
    certain = [s for s in samples if s.confidence == CERTAIN and s.sub_type is not None]
    return _aggregate(certain, lambda s: (s.type_code, s.sub_type))


def _stat(rows):
    x = np.asarray([car for car, _ in rows], dtype=float)
    d0s = [d0 for _, d0 in rows]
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
    )
