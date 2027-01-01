"""로컬 DB 내보내기(export.sh)로 전체 표본을 다시 계산하고 Java 결과와 비교한다 (REQ-STAT-36, PLAN-52).

사용: python -m stats.run --export-dir ~/.bayes/crosscheck [--base-date 2026-11-25]
사건 단위 차이(종목별 값)는 export-dir에만 쓰고, 집계 결과만 stats/RESULT.md에 쓴다 (PLAN-52 D5).
"""

import argparse
import datetime as dt
import math
import os
from collections import Counter, defaultdict

import numpy as np
import pandas as pd

from stats.aggregate import aggregate, aggregate_sub_types
from stats.calendar import event_day
from stats.cars import compute_event, index_returns
from stats.compare import TOLERANCE, compare_price_change, compare_type_stat
from stats.returns import daily_returns
from stats.screening import screen
from stats.types import WINDOWS, Bar, Event, Sample, StatRow

TYPES = ("RIGHTS_ISSUE", "CB_ISSUE", "BUYBACK", "STOCK_CANCEL", "BONUS_ISSUE", "SUPPLY_CONTRACT", "MAJOR_STAKE")
MARKETS = ("KOSPI", "KOSDAQ", "ALL")
# PLAN-52 D4: 7유형 x 3시장 x 4창 전체가 판정 대상
EXPECTED_KEYS = [(t, m, w) for t in TYPES for m in MARKETS for w in WINDOWS]
# type_stat에서 유형 전체를 뜻하는 sub_type
ALL_SUB_TYPES = "-"
CAR_EPS = 1e-6
RESULT_PATH = os.path.join(os.path.dirname(__file__), "RESULT.md")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--export-dir", required=True)
    parser.add_argument("--base-date", type=dt.date.fromisoformat)
    args = parser.parse_args()
    src = os.path.expanduser(args.export_dir)

    data = load(src)
    all_days = data["days"]
    base_date = args.base_date or all_days[-1]
    # 기준일 뒤 달력은 complete 판정, 오염 판정에 쓰지 않는다. D0는 Java와 같이 전체 달력으로 정한다
    days = [d for d in all_days if d <= base_date]

    d0_rows, events, targets = assign_d0(data["disclosure"], data["important"], all_days, base_date)
    results = with_details(compute_all(targets, events, data, days), data["disclosure"])
    py_stat = aggregate([to_sample(r, 0) for r in results.values() if r["market"]])
    py_m1 = aggregate([to_sample(r, -1) for r in results.values() if r["market"]])
    java_stat = load_java_stat(data["type_stat"])
    report = compare_type_stat(py_stat, java_stat, EXPECTED_KEYS)
    py_sub = aggregate_sub_types([to_sample(r, 0) for r in results.values() if r["market"]])
    java_sub = load_java_sub_stat(data["type_stat"])
    sub_report = compare_type_stat(py_sub, java_sub)
    ret_report = compare_price_change(py_stat, java_stat, EXPECTED_KEYS)
    ret_sub_report = compare_price_change(py_sub, java_sub)

    event_diffs = diff_events(results, data["event_return"])
    event_diffs.to_csv(os.path.join(src, "events_diff.csv"), index=False)
    # pandas의 != 는 None끼리도 다르다고 보므로 값끼리 비교한다
    d0_mismatch = sum(1 for a, b in zip(d0_rows["py_d0"], d0_rows["java_d0"]) if a != b)

    write_result(report, sub_report, ret_report, ret_sub_report, py_stat, py_sub, py_m1, results, data["event_return"], data["disclosure"], event_diffs,
                 d0_mismatch, len(d0_rows), base_date)
    print("판정:", "통과" if report.passed else "실패", f"(키 {len(report.rows)}개)")
    print("세부 유형 판정:", "통과" if sub_report.passed else "실패", f"(키 {len(sub_report.rows)}개)")
    print("실제 주가 변화 판정:", "통과" if ret_report.passed else "실패", f"(키 {len(ret_report.rows)}개)")
    print("실제 주가 변화 세부 유형 판정:", "통과" if ret_sub_report.passed else "실패", f"(키 {len(ret_sub_report.rows)}개)")
    print("결과:", RESULT_PATH)
    if not all(r.passed for r in (report, sub_report, ret_report, ret_sub_report)):
        raise SystemExit(1)


def load(src):
    read = lambda name, **kw: pd.read_csv(os.path.join(src, name + ".csv"), **kw)  # noqa: E731
    codes = {"rcept_no": str, "stock_code": str}
    disclosure = read("disclosure", dtype=codes, parse_dates=["rcept_dt", "d0", "first_seen_kst"])
    types = read("disclosure_type")
    prices = read("daily_price", dtype={"stock_code": str}, parse_dates=["trade_date"])
    index = read("market_index", parse_dates=["trade_date"])
    event_return = read("event_return", dtype={"rcept_no": str}, parse_dates=["d0"])
    type_stat = read("type_stat", parse_dates=["period_from", "period_to"])

    # REQ-DATA-07: 거래일은 코스피 지수 행이 있는 날
    kospi = index[index.index_code == "KOSPI"]
    days = sorted(d.date() for d in kospi.trade_date)
    closes = {code: {r.trade_date.date(): float(r.close) for r in g.itertuples()}
              for code, g in index.groupby("index_code")}
    return {
        "disclosure": disclosure,
        "important": {r.type_code: as_bool(r.is_important) for r in types.itertuples()},
        "prices": prices,
        "price_rows": prices.groupby("stock_code").indices,
        "index_closes": closes,
        "event_return": event_return,
        "type_stat": type_stat,
        "days": days,
    }


def as_bool(v):
    return v is True or str(v).lower() in ("t", "true")


def as_date(v):
    return None if pd.isna(v) else v.date()


def assign_d0(disclosure, important, days, base_date):
    """D0를 다시 정하고, 표본 선별 후보(같은 종목 공시)와 대상 공시를 만든다."""
    rows, events, targets = [], defaultdict(list), []
    for r in disclosure.itertuples():
        seen = None if pd.isna(r.first_seen_kst) else r.first_seen_kst.to_pydatetime()
        d0 = event_day(days, seen, r.rcept_dt.date())
        rows.append((r.rcept_no, d0, as_date(r.d0)))
        type_code = None if pd.isna(r.type_code) else r.type_code
        if d0 is None or d0 > base_date or type_code is None or type_code == "OTHER":
            continue
        e = Event(r.rcept_no, r.stock_code, type_code, d0, as_bool(r.is_correction), important[type_code])
        events[r.stock_code].append(e)
        if not e.is_correction and type_code in TYPES:
            targets.append(e)
    return pd.DataFrame(rows, columns=["rcept_no", "py_d0", "java_d0"]), events, targets


def compute_all(targets, events, data, days):
    index_ret = {code: index_returns(days, closes) for code, closes in data["index_closes"].items()}
    by_stock = defaultdict(list)
    for t in targets:
        by_stock[t.stock_code].append(t)

    prices, rows = data["prices"], data["price_rows"]
    results = {}
    for stock, stock_targets in sorted(by_stock.items()):
        idx = rows.get(stock)
        bars = [] if idx is None else [
            Bar(r.trade_date.date(), r.market, float(r.close), float(r.change), int(r.volume))
            for r in prices.iloc[idx].itertuples()]
        stock_ret = daily_returns(days, bars)
        for t in stock_targets:
            res = compute_event(days, t.d0, bars, data["index_closes"], stock_ret=stock_ret, index_ret=index_ret)
            # 제외 사유가 겹치면 시세 사유(NO_PRICE, NO_ESTIMATION)를 먼저 남긴다. REQ에 순서가 없다 (PLAN-52 Deviation)
            reason = res.excluded_reason or screen(t, events[stock], days)
            results[t.rcept_no] = {
                "type_code": t.type_code, "d0": t.d0, "market": res.market, "model": res.model,
                "cars": res.cars, "rets": res.rets, "excluded_reason": reason, "complete": res.complete,
            }
    return results


def with_details(results, disclosure):
    """원문에서 읽은 세부 유형과 확실성을 사건에 붙인다. 파서 값은 Java와 함께 쓰고 집계만 따로 한다."""
    details = {r.rcept_no: (text(r.sub_type), text(r.confidence)) for r in disclosure.itertuples()}
    for rcept_no, r in results.items():
        r["sub_type"], r["confidence"] = details[rcept_no]
    return results


def text(v):
    return None if pd.isna(v) else v


def to_sample(r, start):
    return Sample(r["type_code"], r["market"], r["d0"], r["excluded_reason"], r["complete"],
                  {k: r["cars"][(start, k)] for k in WINDOWS}, r["sub_type"], r["confidence"],
                  r["rets"] if start == 0 else None)


def load_java_stat(df):
    return {(r.type_code, r.market, int(r.win)): java_row(r) for r in df[df.sub_type == ALL_SUB_TYPES].itertuples()}


def load_java_sub_stat(df):
    return {(r.type_code, r.sub_type, r.market, int(r.win)): java_row(r)
            for r in df[df.sub_type != ALL_SUB_TYPES].itertuples()}


def java_row(r):
    return StatRow(
        float(r.mean_car), float(r.median_car), float(r.win_rate), none(r.std_car), none(r.t_stat),
        int(r.sample_n), r.period_from.date(), r.period_to.date(), as_bool(r.visible),
        float(r.mean_ret), float(r.median_ret), float(r.ret_win_rate), bins(r.car_bins), bins(r.ret_bins))


def bins(v):
    """Postgres 배열 글자({1,2,3})."""
    return tuple(int(x) for x in v.strip("{}").split(","))


def none(v):
    return None if pd.isna(v) else float(v)


def diff_events(results, java):
    """사건 단위 불일치. 판정 기준이 아니라 원인 추적용이다 (D4)."""
    java_by = {r.rcept_no: r for r in java.itertuples()}
    out = []
    for rcept_no in sorted(set(results) | set(java_by)):
        p, j = results.get(rcept_no), java_by.get(rcept_no)
        if p is None or j is None:
            out.append((rcept_no, "missing_py" if p is None else "missing_java", None, None))
            continue
        checks = {
            "d0": (p["d0"], as_date(j.d0)),
            "market": (p["market"], None if pd.isna(j.market) else j.market),
            "model": (p["model"], None if pd.isna(j.model) else j.model),
            "excluded_reason": (p["excluded_reason"], None if pd.isna(j.excluded_reason) else j.excluded_reason),
            "complete": (p["complete"], as_bool(j.complete)),
        }
        for field, (a, b) in checks.items():
            if a != b:
                out.append((rcept_no, field, a, b))
        for (s, k), a in p["cars"].items():
            b = none(getattr(j, f"car_{'m1' if s == -1 else '0'}_{k}"))
            if (a is None) != (b is None) or (a is not None and abs(a - b) > CAR_EPS):
                out.append((rcept_no, f"car_{s}_{k}", a, b))
        for k, a in p["rets"].items():
            b = none(getattr(j, f"ret_0_{k}"))
            if (a is None) != (b is None) or (a is not None and abs(a - b) > CAR_EPS):
                out.append((rcept_no, f"ret_0_{k}", a, b))
    return pd.DataFrame(out, columns=["rcept_no", "field", "python", "java"])


def count_based_mean(x):
    """참고: 양 끝에서 1% 개수만큼 자르는 정의(D3 B)."""
    x = np.sort(np.asarray(x, dtype=float))
    k = int(math.floor(len(x) * 0.01))
    if k == 0:
        return float(x.mean())
    return float(np.clip(x, x[k], x[len(x) - 1 - k]).mean())


def pct(v, digits=4):
    return "-" if v is None else f"{v * 100:.{digits}f}"


def sub_type_section(report, results):
    lines = ["", "## 세부 유형별 판정 (PLAN-89)", "",
             "상세가 CERTAIN인 사건만 넣는다. 표본 30건 이상(visible)인 키만 싣는다", "",
             f"- visible 키 {len(report.rows)}개, 허용 {TOLERANCE * 100:.1f}%p: **{'통과' if report.passed else '실패'}**",
             f"- 최대 차이: {pct(max((r.diff for r in report.rows if r.diff is not None), default=None), 6)}%p",
             "", "| 유형 | 세부 유형 | 시장 | 창 | Python | Java | 차이(%p) | 판정 |", "|---|---|---|---|---|---|---|---|"]
    for r in report.rows:
        t, sub, m, w = r.key
        lines.append(f"| {t} | {sub} | {m} | {w} | {pct(r.py_mean)} | {pct(r.java_mean)} | {pct(r.diff, 6)} | {'O' if r.ok else 'X'} |")

    included = [r for r in results.values() if r["market"] and not r["excluded_reason"] and r["complete"]]
    counts = Counter((r["type_code"], r["sub_type"] or "없음", r["confidence"] or "채우지 않음") for r in included)
    lines += ["", "표본 사건의 세부 유형과 확실성:", "", "| 유형 | 세부 유형 | 확실성 | 건수 |", "|---|---|---|---|"]
    lines += [f"| {t} | {s} | {c} | {n:,} |" for (t, s, c), n in sorted(counts.items())]
    return lines


def price_change_section(report, sub_report, py_stat, py_sub):
    lines = ["", "## 실제 주가 변화 판정 (PLAN-98, REQ-STAT-42)", "",
             "평균 차이가 허용 범위이고 중앙값, 0보다 큰 비율, 표본 수, CAR와 주가 변화의 구간별 건수가 모두 같아야 O다", ""]
    for name, r in (("유형 전체", report), ("세부 유형", sub_report)):
        worst = max((x.diff for x in r.rows if x.diff is not None), default=None)
        lines.append(f"- {name}: 키 {len(r.rows)}개, 평균 최대 차이 {pct(worst, 6)}%p: **{'통과' if r.passed else '실패'}**")
    lines += ["", "구간은 -15% 미만, -15 ~ -10, -10 ~ -5, -5 ~ 0, 0 ~ 5, 5 ~ 10, 10 ~ 15, 15% 이상 순서이고 아래 경계를 포함한다", "",
              "| 유형 | 세부 유형 | 시장 | 창 | Python | Java | 차이(%p) | 주가 변화 구간별 건수 | 판정 |",
              "|---|---|---|---|---|---|---|---|---|"]
    for r in report.rows + sub_report.rows:
        t, sub, m, w = r.key if len(r.key) == 4 else (r.key[0], ALL_SUB_TYPES, *r.key[1:])
        stat = (py_sub if len(r.key) == 4 else py_stat).get(r.key)
        counts = " / ".join(f"{n:,}" for n in stat.ret_bins) if stat else "-"
        lines.append(f"| {t} | {sub} | {m} | {w} | {pct(r.py_mean)} | {pct(r.java_mean)} | {pct(r.diff, 6)} | {counts} | {'O' if r.ok else 'X'} |")
    return lines


def write_result(report, sub_report, ret_report, ret_sub_report, py_stat, py_sub, py_m1, results, java_er, disclosure,
                 event_diffs, d0_mismatch, d0_total, base_date):
    lines = [
        "# 통계 교차검증 결과 (PLAN-52, REQ-STAT-36)",
        "",
        f"> 생성: python -m stats.run, 기준일 {base_date}. 값은 %(CAR 0.01 = 1%), 차이는 %p. 집계 값만 싣는다 (D5)",
        "",
        "## 판정",
        "",
        f"- visible 키 {len(report.rows)}개, 허용 {TOLERANCE * 100:.1f}%p: **{'통과' if report.passed else '실패'}**",
        f"- 최대 차이: {pct(max((r.diff for r in report.rows if r.diff is not None), default=None), 6)}%p",
        "",
        "| 유형 | 시장 | 창 | Python | Java | 차이(%p) | 판정 |",
        "|---|---|---|---|---|---|---|",
    ]
    for r in report.rows:
        t, m, w = r.key
        lines.append(f"| {t} | {m} | {w} | {pct(r.py_mean)} | {pct(r.java_mean)} | {pct(r.diff, 6)} | {'O' if r.ok else 'X'} |")

    lines += sub_type_section(sub_report, results)
    lines += price_change_section(ret_report, ret_sub_report, py_stat, py_sub)

    py_reasons = Counter((r["type_code"], r["excluded_reason"] or "표본") for r in results.values())
    types_by_rcept = dict(zip(disclosure.rcept_no, disclosure.type_code))
    java_reasons = Counter((types_by_rcept.get(r.rcept_no), "표본" if pd.isna(r.excluded_reason) else r.excluded_reason)
                           for r in java_er.itertuples())
    reasons = ["표본", "CONTAMINATED", "DUPLICATE", "NO_PRICE", "NO_ESTIMATION"]
    lines += ["", "## 제외 사유별 건수 (GATE-11)", "", "Python / Java", "",
              "| 유형 | " + " | ".join(reasons) + " |", "|---|" + "---|" * len(reasons)]
    for t in TYPES:
        cells = [f"{py_reasons[(t, x)]:,} / {java_reasons[(t, x)]:,}" for x in reasons]
        lines.append(f"| {t} | " + " | ".join(cells) + " |")

    counts = event_diffs.field.value_counts().to_dict() if len(event_diffs) else {}
    lines += ["", "## 사건 단위 불일치 (원인 추적용, D4)", "",
              f"- D0: {d0_mismatch:,} / {d0_total:,}건 다름",
              f"- 대상 사건: Python {len(results):,}, Java {len(java_er):,}"]
    lines += [f"- {field}: {n:,}건" for field, n in sorted(counts.items())] or ["- 없음"]

    lines += ["", "## CAR(0,k)와 CAR(-1,k) (OQ-11, ALL 시장, 윈저라이즈 평균)", "",
              "| 유형 | " + " | ".join(f"(0,{k}) / (-1,{k})" for k in WINDOWS) + " |", "|---|" + "---|" * len(WINDOWS)]
    for t in TYPES:
        cells = []
        for k in WINDOWS:
            a, b = py_stat.get((t, "ALL", k)), py_m1.get((t, "ALL", k))
            cells.append(f"{pct(a and a.mean_car, 2)} / {pct(b and b.mean_car, 2)}")
        lines.append(f"| {t} | " + " | ".join(cells) + " |")

    lines += ["", "## 참고: 개수 기준 윈저라이즈(D3 B)와의 차이", ""]
    worst = 0.0
    by_key = defaultdict(list)
    for r in results.values():
        if r["market"] and not r["excluded_reason"] and r["complete"]:
            for k in WINDOWS:
                v = r["cars"][(0, k)]
                if v is not None:
                    by_key[(r["type_code"], r["market"], k)].append(v)
                    by_key[(r["type_code"], "ALL", k)].append(v)
    for key, values in by_key.items():
        if key in py_stat and py_stat[key].visible:
            worst = max(worst, abs(count_based_mean(values) - py_stat[key].mean_car))
    lines.append(f"- visible 키 최대 차이: {pct(worst, 6)}%p")

    with open(RESULT_PATH, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
