"""계산에 오가는 값. 동작은 없다."""

from typing import Dict, NamedTuple, Optional, Tuple
import datetime as dt

MARKET_MODEL = "MARKET_MODEL"
MARKET_ADJ = "MARKET_ADJ"

CONTAMINATED = "CONTAMINATED"
NO_PRICE = "NO_PRICE"
NO_ESTIMATION = "NO_ESTIMATION"
DUPLICATE = "DUPLICATE"

CERTAIN = "CERTAIN"
UNCERTAIN = "UNCERTAIN"

WINDOWS = (0, 1, 5, 20)


class Bar(NamedTuple):
    """daily_price 한 행."""

    trade_date: dt.date
    market: str
    close: float
    change: float
    volume: int


class Event(NamedTuple):
    """표본 선별에 쓰는 공시. is_important는 disclosure_type의 값이다."""

    rcept_no: str
    stock_code: str
    type_code: str
    d0: dt.date
    is_correction: bool
    is_important: bool


class Fit(NamedTuple):
    model: str
    alpha: float
    beta: float


class EventResult(NamedTuple):
    """cars 키는 (시작, k). 시작 0은 CAR(0, +k), -1은 CAR(-1, +k). rets 키는 k, 값은 실제 주가 변화 RET(0, +k)."""

    market: Optional[str]
    model: Optional[str]
    cars: Dict[tuple, Optional[float]]
    excluded_reason: Optional[str]
    complete: bool
    rets: Dict[int, Optional[float]] = {}


class Sample(NamedTuple):
    """집계 입력 한 사건. cars, rets 키는 창 k(0, 1, 5, 20), 값은 CAR(0, +k)와 RET(0, +k). rets가 없으면 CAR만 집계한다."""

    type_code: str
    market: str
    d0: dt.date
    excluded_reason: Optional[str]
    complete: bool
    cars: Dict[int, Optional[float]]
    sub_type: Optional[str] = None
    confidence: Optional[str] = None
    rets: Optional[Dict[int, Optional[float]]] = None


class StatRow(NamedTuple):
    mean_car: float
    median_car: float
    win_rate: float
    std_car: Optional[float]
    t_stat: Optional[float]
    sample_n: int
    period_from: dt.date
    period_to: dt.date
    visible: bool
    mean_ret: Optional[float] = None
    median_ret: Optional[float] = None
    ret_win_rate: Optional[float] = None
    car_bins: Optional[Tuple[int, ...]] = None
    ret_bins: Optional[Tuple[int, ...]] = None
