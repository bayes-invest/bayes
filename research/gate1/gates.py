"""게이트 1 판정 보조 (REQ-GATE-07, REQ-GATE-09). 판정은 사용자가 한다 (REQ-GATE-12)."""

from typing import Dict, List, NamedTuple

from stats.types import StatRow

GATE_MARKET = "ALL"
GATE_WINDOW = 5
MIN_SAMPLE = 30
MIN_SAMPLE_TYPES = 4
MIN_SIGN_TYPES = 3


class GateResult(NamedTuple):
    passed: bool
    types: List[str]


def sample_gate(stats: Dict[tuple, StatRow]) -> GateResult:
    """stats 키는 (type_code, market, win). 통과 유형은 ALL 시장 5일 창 표본이 기준 이상인 유형."""
    # 기획 §10 (REQ-GATE-09): MVP 유형 중 4개 이상이 표본 30건 이상. 메시지 통계 창(REQ-SND-25) 기준
    types = sorted(
        t for (t, market, win), row in stats.items()
        if market == GATE_MARKET and win == GATE_WINDOW and row.sample_n >= MIN_SAMPLE
    )
    return GateResult(len(types) >= MIN_SAMPLE_TYPES, types)


def sign_gate(ours: Dict[str, float], literature: Dict[str, int]) -> GateResult:
    """ours는 유형별 평균 CAR, literature는 유형별 선행 연구 부호(+1, -1). 통과 유형은 부호가 같은 유형."""
    # 기획 §10 (REQ-GATE-07): 3개 이상 유형에서 결과 부호가 선행 연구와 같다. 평균 0은 부호가 없다
    types = sorted(
        t for t, mean in ours.items()
        if t in literature and mean != 0 and (1 if mean > 0 else -1) == literature[t]
    )
    return GateResult(len(types) >= MIN_SIGN_TYPES, types)
