"""게이트 1 판정 근거 계산 (PLAN-56).

사용: python -m gate1.run --export-dir ~/.bayes/crosscheck [--base-date 2026-11-25] [--reuse]
입력은 stats와 같은 내보내기(export.sh)다. 사건 단위 값은 export-dir에만 쓰고(CACHE_NAME),
집계 값만 gate1/RESULT.md에 쓴다 (REQ-DATA-09).
"""

import argparse
import datetime as dt
import os
import pickle
from collections import Counter, defaultdict

import pandas as pd

from gate1.gates import GATE_WINDOW, sample_gate, sign_gate
from gate1.literature import LITERATURE, RIGHTS_ISSUE_METHODS, RIGHTS_ISSUE_METHODS_UNSIGNED, UNSIGNED
from gate1.profile import OFFSETS, ProfileSample, event_ar, filing_day_d0, next_day_d0, profile
from stats.aggregate import ALL, aggregate, aggregate_sub_types
from stats.calendar import event_day, index_of
from stats.cars import compute_event, index_returns
from stats.model import fit_market_model
from stats.returns import daily_returns
from stats.run import TYPES, as_bool, load, with_details
from stats.screening import screen
from stats.types import CONTAMINATED, DUPLICATE, NO_ESTIMATION, NO_PRICE, WINDOWS, Bar, Event, Sample

RESULT_PATH = os.path.join(os.path.dirname(__file__), "RESULT.md")
# 저장하는 값의 모양이 바뀌면 이름도 바꾼다
CACHE_NAME = "gate1_events_v2.pkl"

# 창 후보 (PLAN-56 구현 계획 2). 값은 (D0 규칙, CAR 시작)
CANDIDATES = {
    "a": "백필 D0 = 접수일 다음 거래일, CAR(0,k) (#57 전 규칙)",
    "b": "백필 D0 = 접수일(거래일이면, 아니면 다음 거래일), CAR(0,k) (채택, REQ-STAT-03)",
    "c": "백필 D0 = 접수일 다음 거래일, CAR(-1,k)",
}
SIGN_WINDOWS = (1, 5)
# 일별 AR 절대값이 이보다 크면 시세 확인 대상으로 센다 (GATE-12: 계산 오류부터 의심)
AR_FLAG = 1.0
# 가격제한폭 ±30%에 반올림 여유를 둔 값. 넘으면 정상 거래일끼리의 수익률로 보기 어렵다 (정리매매, 기준가 재설정 누락 등)
LIMIT_BREAK = 0.305


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--export-dir", required=True)
    parser.add_argument("--base-date", type=dt.date.fromisoformat)
    parser.add_argument("--reuse", action="store_true", help="export-dir의 사건 단위 계산 결과를 다시 쓴다")
    args = parser.parse_args()
    src = os.path.expanduser(args.export_dir)
    cache = os.path.join(src, CACHE_NAME)

    if args.reuse and os.path.exists(cache):
        with open(cache, "rb") as f:
            saved = pickle.load(f)
    else:
        saved = compute_candidates(load(src), args.base_date)
        with open(cache, "wb") as f:
            pickle.dump(saved, f)

    write_result(saved)
    print("결과:", RESULT_PATH)


def compute_candidates(data, base_date_arg):
    all_days = data["days"]
    base_date = base_date_arg or all_days[-1]
    days = [d for d in all_days if d <= base_date]
    results = {}
    for name, rule in (("next", next_day_rule), ("filing", filing_day_rule)):
        events, targets = assign(data["disclosure"], data["important"], all_days, base_date, rule)
        results[name] = with_details(compute(targets, events, data, days), data["disclosure"])
    return {"base_date": base_date, "results": results}


def next_day_rule(days, seen, rcept_dt):
    # 창 후보 (a), (c): #57 전 규칙. 실시간 수집분은 REQ-STAT-02 그대로
    return next_day_d0(days, rcept_dt) if seen is None else event_day(days, seen, rcept_dt)


def filing_day_rule(days, seen, rcept_dt):
    # 창 후보 (b): 채택 규칙. 실시간 수집분은 REQ-STAT-02 그대로
    return filing_day_d0(days, rcept_dt) if seen is None else event_day(days, seen, rcept_dt)


def assign(disclosure, important, all_days, base_date, rule):
    """stats.run.assign_d0와 같고 D0 규칙만 받는다. 오염 판정에 쓰는 같은 종목 공시도 같은 규칙으로 정한다."""
    events, targets = defaultdict(list), []
    for r in disclosure.itertuples():
        seen = None if pd.isna(r.first_seen_kst) else r.first_seen_kst.to_pydatetime()
        d0 = rule(all_days, seen, r.rcept_dt.date())
        type_code = None if pd.isna(r.type_code) else r.type_code
        if d0 is None or d0 > base_date or type_code is None or type_code == "OTHER":
            continue
        e = Event(r.rcept_no, r.stock_code, type_code, d0, as_bool(r.is_correction), important[type_code])
        events[r.stock_code].append(e)
        if not e.is_correction and type_code in TYPES:
            targets.append(e)
    return events, targets


def compute(targets, events, data, days):
    index_ret = {code: index_returns(days, closes) for code, closes in data["index_closes"].items()}
    by_stock = defaultdict(list)
    for t in targets:
        by_stock[t.stock_code].append(t)

    prices, rows = data["prices"], data["price_rows"]
    out = {}
    for stock, stock_targets in sorted(by_stock.items()):
        idx = rows.get(stock)
        bars = [] if idx is None else [
            Bar(r.trade_date.date(), r.market, float(r.close), float(r.change), int(r.volume))
            for r in prices.iloc[idx].itertuples()]
        stock_ret = daily_returns(days, bars)
        for t in stock_targets:
            res = compute_event(days, t.d0, bars, data["index_closes"], stock_ret=stock_ret, index_ret=index_ret)
            reason = res.excluded_reason or screen(t, events[stock], days)
            ar = {o: None for o in OFFSETS}
            if res.model is not None:
                market_ret = index_ret[res.market]
                fit = fit_market_model(days, t.d0, stock_ret, market_ret)
                ar = event_ar(days, t.d0, fit, stock_ret, market_ret)
            out[t.rcept_no] = {
                "type_code": t.type_code, "d0": t.d0, "market": res.market, "cars": res.cars,
                "excluded_reason": reason, "complete": res.complete, "ar": ar,
                "limit_break": limit_break(days, t.d0, stock_ret),
            }
    return out


def limit_break(days, d0, stock_ret):
    """CAR 창 D-1 ~ D+20 안에 가격제한폭을 넘는 일별 수익률이 있는지."""
    i0 = index_of(days, d0)
    if i0 is None:
        return False
    window = days[max(i0 - 1, 0):i0 + max(WINDOWS) + 1]
    return any(stock_ret.get(d) is not None and abs(stock_ret[d]) > LIMIT_BREAK for d in window)


def samples(results, start, include=()):
    """include에 있는 제외 사유는 포함으로 본다 (GATE-11 영향 비교)."""
    return [Sample(r["type_code"], r["market"], r["d0"], None if r["excluded_reason"] in include else r["excluded_reason"],
                   r["complete"], {k: r["cars"][(start, k)] for k in WINDOWS},
                   r["sub_type"], r["confidence"])
            for r in results.values() if r["market"]]


def candidate_stats(results):
    return {
        "a": aggregate(samples(results["next"], 0)),
        "b": aggregate(samples(results["filing"], 0)),
        "c": aggregate(samples(results["next"], -1)),
    }


def pct(v, digits=2):
    return "-" if v is None else f"{v * 100:.{digits}f}"


def mean_t(row):
    if row is None:
        return "-"
    t = "-" if row.t_stat is None else f"{row.t_stat:.1f}"
    return f"{pct(row.mean_car)} ({t})"


def write_result(saved):
    results, base_date = saved["results"], saved["base_date"]
    stats = candidate_stats(results)
    lines = [
        "# 게이트 1 판정 근거 (PLAN-56)",
        "",
        f"> 생성: python -m gate1.run, 기준일 {base_date}. 값은 %, 괄호는 t값. 집계 값만 싣는다 (REQ-DATA-09)",
        "> 판정은 사용자가 한다 (REQ-GATE-12). 이 파일은 근거다",
        "",
        "## 창 후보 (OQ-11 후속)",
        "",
    ]
    lines += [f"- ({k}) {v}" for k, v in CANDIDATES.items()]
    lines += profile_section(results["next"])
    lines += flag_section(results["next"])
    lines += candidate_section(stats)
    lines += sign_section(stats)
    lines += method_section(results["filing"])
    lines += sample_section(stats)
    lines += exclusion_section(results["filing"], stats["b"])
    lines += limit_section(results["filing"])
    with open(RESULT_PATH, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")


def profile_section(results):
    prof = profile([ProfileSample(r["type_code"], r["excluded_reason"], r["complete"], r["ar"])
                    for r in results.values() if r["market"]])
    head = "| 유형 | n | " + " | ".join(f"D{o:+d}" if o else "D0" for o in OFFSETS) + " |"
    lines = ["", "## 일별 평균 AR 프로필 (후보 a의 D0 기준, ALL 시장)", "",
             "백필 D0는 접수일 다음 거래일이라 접수일이 거래일이면 D-1이다. 평균(위)과 중앙값(아래)",
             "", head, "|---|---|" + "---|" * len(OFFSETS)]
    for t in TYPES:
        n = prof.get((t, 0)).n if (t, 0) in prof else 0
        means = [pct(prof[(t, o)].mean_ar) if (t, o) in prof else "-" for o in OFFSETS]
        medians = [pct(prof[(t, o)].median_ar) if (t, o) in prof else "-" for o in OFFSETS]
        lines.append(f"| {t} 평균 | {n:,} | " + " | ".join(means) + " |")
        lines.append(f"| {t} 중앙값 | | " + " | ".join(medians) + " |")
    return lines


def flag_section(results):
    flags = Counter((r["type_code"], o) for r in results.values() if r["market"]
                    for o, v in r["ar"].items() if v is not None and abs(v) > AR_FLAG)
    lines = ["", f"### 일별 AR 절대값 {AR_FLAG * 100:.0f}% 초과 관측 (제외 여부와 무관, 프로필 창 안)", ""]
    if not flags:
        return lines + ["- 없음"]
    return lines + [f"- {t} D{o:+d}: {n}건" for (t, o), n in sorted(flags.items())]


def candidate_section(stats):
    lines = ["", "## 창 후보별 평균 CAR (ALL 시장, 윈저라이즈 평균)", "",
             "| 유형 | 창 | (a) | (b) | (c) | n (a) | n (b) |", "|---|---|---|---|---|---|---|"]
    for t in TYPES:
        for k in WINDOWS:
            key = (t, ALL, k)
            cells = [mean_t(stats[c].get(key)) for c in "abc"]
            na = stats["a"][key].sample_n if key in stats["a"] else 0
            nb = stats["b"][key].sample_n if key in stats["b"] else 0
            lines.append(f"| {t} | {k} | " + " | ".join(cells) + f" | {na:,} | {nb:,} |")
    return lines


def sign_section(stats):
    lines = ["", "## GATE-07 선행 연구 부호 비교 (ALL 시장)", ""]
    if not LITERATURE:
        return lines + ["- 선행 연구 표가 비어 있다"]
    lines += ["| 유형 | 선행 연구 | " + " | ".join(f"({c}) k={k}" for c in "abc" for k in SIGN_WINDOWS) + " |",
              "|---|---|" + "---|" * (3 * len(SIGN_WINDOWS))]
    passed = {}
    for c in "abc":
        for k in SIGN_WINDOWS:
            ours = {t: stats[c][(t, ALL, k)].mean_car for t in TYPES if (t, ALL, k) in stats[c]}
            passed[(c, k)] = sign_gate(ours, {t: lit.sign for t, lit in LITERATURE.items()})
    for t in TYPES:
        lit = LITERATURE.get(t)
        cells = []
        for c in "abc":
            for k in SIGN_WINDOWS:
                row = stats[c].get((t, ALL, k))
                mark = "O" if t in passed[(c, k)].types else ("-" if lit is None else "X")
                cells.append(f"{pct(row and row.mean_car)} {mark}")
        lit_cell = "없음" if lit is None else ("양(+)" if lit.sign > 0 else "음(-)")
        lines.append(f"| {t} | {lit_cell} | " + " | ".join(cells) + " |")
    lines += ["", "부호가 같은 유형 수 (3개 이상이면 통과):", ""]
    lines += [f"- ({c}) k={k}: {len(g.types)}개 {'통과' if g.passed else '미달'} ({', '.join(g.types) or '없음'})"
              for (c, k), g in passed.items()]
    lines += ["", "O는 부호 일치, X는 불일치, -는 선행 연구 부호가 없어 세지 않음", "", "### 출처", ""]
    for t, lit in LITERATURE.items():
        for s in lit.studies:
            lines.append(f"- {t}: {s.citation}. 표본 {s.sample}, 창 {s.window}. {s.finding}")
        if lit.note:
            lines.append(f"  - 차이: {lit.note}")
    for t, u in UNSIGNED.items():
        lines.append(f"- {t}: 부호 없음. {u.reason}")
        lines += [f"  - {s.citation}. 표본 {s.sample}, 창 {s.window}. {s.finding}" for s in u.studies]
    return lines


def method_section(results):
    """유상증자 배정 방식별 비교 (REQ-GATE-12의 조건). 채택 규칙(후보 b)만 쓰고 판정 창은 SIGN_WINDOWS다."""
    own = aggregate_sub_types(samples(results, 0))
    around = aggregate_sub_types(samples(results, -1))
    lines = ["", "## GATE-12 조건: 유상증자 배정 방식별 부호 (후보 b, ALL 시장)", "",
             "상세가 CERTAIN인 사건만 넣는다. 판정은 CAR(0,1)과 CAR(0,5)로 하고 나머지는 참고다", "",
             "| 배정 방식 | 선행 연구 | n | CAR(0,0) | CAR(0,1) | CAR(0,5) | CAR(-1,+1) | 중앙값 CAR(0,1) | 중앙값 CAR(0,5) |",
             "|---|---|---|---|---|---|---|---|---|"]
    for method in (*RIGHTS_ISSUE_METHODS, *RIGHTS_ISSUE_METHODS_UNSIGNED):
        lit = RIGHTS_ISSUE_METHODS.get(method)
        rows = {k: own.get(("RIGHTS_ISSUE", method, ALL, k)) for k in WINDOWS}
        cells = [mean_t(rows[0])]
        for k in SIGN_WINDOWS:
            cells.append(f"{mean_t(rows[k])} {sign_mark(rows[k], lit)}")
        cells.append(mean_t(around.get(("RIGHTS_ISSUE", method, ALL, 1))))
        cells += [pct(rows[k] and rows[k].median_car) for k in SIGN_WINDOWS]
        lit_cell = "없음" if lit is None else ("양(+)" if lit.sign > 0 else "음(-)")
        n = rows[1].sample_n if rows[1] else 0
        lines.append(f"| {method} | {lit_cell} | {n:,} | " + " | ".join(cells) + " |")
    lines += ["", "O는 부호 일치, X는 불일치, -는 선행 연구 부호가 없음. n은 1일 창", "", "### 배정 방식별 출처", ""]
    for method, lit in RIGHTS_ISSUE_METHODS.items():
        lines += [f"- {method}: {s.citation}. 표본 {s.sample}, 창 {s.window}. {s.finding}" for s in lit.studies]
        if lit.note:
            lines.append(f"  - 참고: {lit.note}")
    lines += [f"- {method}: 부호 없음. {u.reason}" for method, u in RIGHTS_ISSUE_METHODS_UNSIGNED.items()]
    return lines


def sign_mark(row, lit):
    if row is None or lit is None:
        return "-"
    return "O" if row.mean_car * lit.sign > 0 else "X"


def sample_section(stats):
    lines = ["", f"## GATE-09 표본 (ALL 시장, {GATE_WINDOW}일 창, 30건 이상 유형 4개 이상)", ""]
    for c in "abc":
        g = sample_gate(stats[c])
        lines.append(f"- ({c}): {len(g.types)}개 {'통과' if g.passed else '미달'} ({', '.join(g.types)})")
    lines += ["", "| 유형 | " + " | ".join(f"n ({c})" for c in "abc") + " |", "|---|---|---|---|"]
    for t in TYPES:
        key = (t, ALL, GATE_WINDOW)
        lines.append(f"| {t} | " + " | ".join(f"{stats[c][key].sample_n:,}" if key in stats[c] else "0" for c in "abc") + " |")
    return lines


def exclusion_section(results, adopted):
    reasons = [None, CONTAMINATED, DUPLICATE, NO_PRICE, NO_ESTIMATION]
    counts = Counter((r["type_code"], r["excluded_reason"]) for r in results.values())
    incomplete = Counter(r["type_code"] for r in results.values() if not r["excluded_reason"] and not r["complete"])
    gap = Counter(r["type_code"] for r in results.values()
                  if not r["excluded_reason"] and r["complete"] and r["cars"][(0, GATE_WINDOW)] is None)
    lines = ["", "## GATE-11 제외 사유 (후보 b, 채택 규칙)", "",
             "비율은 유형별 대상 공시 대비. 창 결측은 제외 사유는 없지만 D0 ~ D+5 안에 수익률이 없는 날(거래정지)이 있어 5일 창에서 빠진 사건",
             "", "| 유형 | 대상 | 표본 후보 | CONTAMINATED | DUPLICATE | NO_PRICE | NO_ESTIMATION | 미완 | 5일 창 결측 |",
             "|---|---|---|---|---|---|---|---|---|"]
    for t in TYPES:
        total = sum(counts[(t, x)] for x in reasons)
        cells = [f"{counts[(t, x)]:,} ({counts[(t, x)] / total * 100:.1f}%)" for x in reasons]
        lines.append(f"| {t} | {total:,} | " + " | ".join(cells) + f" | {incomplete[t]:,} | {gap[t]:,} |")

    with_cont = aggregate(samples(results, 0, include=(CONTAMINATED,)))
    only_cont = aggregate([s._replace(excluded_reason=None) for s in samples(results, 0)
                           if s.excluded_reason == CONTAMINATED])
    lines += ["", f"### 오염 제외가 평균을 바꾸는 정도 (ALL 시장, {GATE_WINDOW}일 창)", "",
              "| 유형 | 제외 후 (현재) | 오염 포함 | 오염 사건만 | n 현재 / 포함 / 오염만 |", "|---|---|---|---|---|"]
    for t in TYPES:
        key = (t, ALL, GATE_WINDOW)
        a, b, o = adopted.get(key), with_cont.get(key), only_cont.get(key)
        ns = " / ".join(f"{x.sample_n:,}" if x else "0" for x in (a, b, o))
        lines.append(f"| {t} | {mean_t(a)} | {mean_t(b)} | {mean_t(o)} | {ns} |")
    return lines


def limit_section(results):
    included = [r for r in results.values() if r["market"] and not r["excluded_reason"] and r["complete"]]
    total = Counter(r["type_code"] for r in included)
    broken = Counter(r["type_code"] for r in included if r["limit_break"])
    lines = ["", f"## GATE-12 참고: 가격제한폭을 넘는 일별 수익률 (후보 b, 표본 사건의 D-1 ~ D+{max(WINDOWS)})", "",
             f"절대값 {LIMIT_BREAK * 100:.1f}% 초과. 집계 평균은 1%, 99% 분위로 자르므로 영향은 작다", "",
             "| 유형 | 표본 사건 | 해당 사건 |", "|---|---|---|"]
    lines += [f"| {t} | {total[t]:,} | {broken[t]:,} |" for t in TYPES]
    return lines


if __name__ == "__main__":
    main()
