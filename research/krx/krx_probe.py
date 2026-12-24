"""KRX Open API 확인 스크립트 (#41 2단계, ADR-0008).

인증키는 환경변수 KRX_API_KEY에서만 읽는다. 키 값은 출력하거나 파일에 쓰지 않는다.
원본 응답은 --cache 디렉터리(기본: 환경변수 KRX_CACHE_DIR)에 날짜별로 저장하고, 커밋하지 않는다.
record 명령의 출력은 gitignore한 research/krx/recordings/에 둔다. 실제 응답은 커밋하지 않고,
테스트 응답은 형식과 사례 관계만 따라 숫자를 지어낸 합성 응답으로 만든다 (REQ-DATA-09, #58).

사용 예:
  python -I research/krx/krx_probe.py get sto/stk_bydd_trd 20250102
  python -I research/krx/krx_probe.py scan sto/ksq_bydd_trd 20210101 20211231
  python -I research/krx/krx_probe.py adjust sto/stk_bydd_trd 20210101 20211231
  python -I research/krx/krx_probe.py record sto/stk_bydd_trd 20210415 035720,005930 research/krx/recordings/out.json
  python -I research/krx/krx_probe.py history 202101 202611
  python -I research/krx/krx_probe.py presence sto/ksq_bydd_trd 20210301 20210331 035720
  python -I research/krx/krx_probe.py watch sto/stk_bydd_trd 20261124 10:00 10
"""

import datetime as dt
import json
import os
import sys
import time
import urllib.error
import urllib.request

BASE_URL = "https://data-dbg.krx.co.kr/svc/apis/"
PAUSE_SECONDS = 0.2


def api_key():
    key = os.environ.get("KRX_API_KEY", "")
    if not key:
        sys.exit("KRX_API_KEY 환경변수가 없다")
    return key


def cache_dir():
    path = os.environ.get("KRX_CACHE_DIR", "")
    if not path:
        sys.exit("KRX_CACHE_DIR 환경변수로 원본 응답 저장 위치를 지정한다 (커밋하지 않는 경로)")
    os.makedirs(path, exist_ok=True)
    return path


def cache_path(api, bas_dd):
    return os.path.join(cache_dir(), api.replace("/", "_") + "_" + bas_dd + ".json")


def fetch(api, bas_dd, use_cache=True):
    """(status, body bytes, 경과 초)를 돌려준다. 200 응답만 캐시한다."""
    path = cache_path(api, bas_dd)
    if use_cache and os.path.exists(path):
        with open(path, "rb") as f:
            return 200, f.read(), 0.0
    request = urllib.request.Request(
        BASE_URL + api + "?basDd=" + bas_dd,
        headers={"AUTH_KEY": api_key(), "Accept": "application/json"},
    )
    started = time.time()
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            status, body = response.status, response.read()
    except urllib.error.HTTPError as e:
        status, body = e.code, e.read()
    elapsed = time.time() - started
    time.sleep(PAUSE_SECONDS)
    if status == 200:
        with open(path, "wb") as f:
            f.write(body)
    return status, body, elapsed


def rows(body):
    data = json.loads(body.decode("utf-8"))
    return data.get("OutBlock_1", [])


def weekdays(start, end):
    day = dt.datetime.strptime(start, "%Y%m%d").date()
    last = dt.datetime.strptime(end, "%Y%m%d").date()
    while day <= last:
        if day.weekday() < 5:
            yield day.strftime("%Y%m%d")
        day += dt.timedelta(days=1)


def to_number(text):
    text = (text or "").replace(",", "").strip()
    if text in ("", "-"):
        return None
    return float(text)


def cmd_get(api, bas_dd):
    status, body, elapsed = fetch(api, bas_dd, use_cache=False)
    print(f"status={status} bytes={len(body)} elapsed={elapsed:.2f}s")
    if status != 200:
        print(body[:500].decode("utf-8", "replace"))
        return
    items = rows(body)
    print(f"rows={len(items)}")
    if items:
        print("fields=" + ",".join(items[0].keys()))
        print(json.dumps(items[0], ensure_ascii=False))


def cmd_scan(api, start, end):
    for bas_dd in weekdays(start, end):
        status, body, _ = fetch(api, bas_dd)
        count = len(rows(body)) if status == 200 else -1
        print(f"{bas_dd} status={status} rows={count}")


def cmd_adjust(api, start, end):
    """기준가(종가 - 전일대비)가 직전 거래일 종가와 다른 행을 찾는다.

    NEW: 범위 안에서 처음 보인 종목(범위 첫날은 출력하지 않는다)
    RESUME: 응답에서 빠졌다가 다시 보인 종목. last_close는 마지막으로 보인 날의 종가
    ADJ: 직전 거래일에도 있었는데 기준가가 그날 종가와 다른 종목(기업 행위 기준가 조정 후보)
    끝에 등락률이 전일대비 / 기준가와 맞지 않는 행 수를 요약한다.
    """
    last = {}
    previous_day = set()
    first_day = True
    checked = mismatched = zero_volume = 0
    for bas_dd in weekdays(start, end):
        status, body, _ = fetch(api, bas_dd)
        if status != 200:
            continue
        items = rows(body)
        if not items:
            continue
        today = set()
        for item in items:
            code = item["ISU_CD"]
            close = to_number(item["TDD_CLSPRC"])
            change = to_number(item["CMPPREVDD_PRC"])
            fluc = to_number(item["FLUC_RT"])
            volume = to_number(item["ACC_TRDVOL"]) or 0
            today.add(code)
            if volume == 0:
                zero_volume += 1
            if close is None or change is None:
                continue
            base = close - change
            if base and fluc is not None:
                checked += 1
                if abs(change / base * 100 - fluc) > 0.006:
                    mismatched += 1
                    print(f"{bas_dd}\t{code}\t{item['ISU_NM']}\tFLUC_MISMATCH\tbase={base:.0f}\tchange={change:.0f}\tfluc={fluc}")
            seen = last.get(code)
            tag = f"{bas_dd}\t{code}\t{item['ISU_NM']}"
            tail = f"base={base:.0f}\tclose={close:.0f}\tfluc={item['FLUC_RT']}\tvol={volume:.0f}"
            if seen is None:
                if not first_day:
                    print(f"{tag}\tNEW\t{tail}")
            elif code not in previous_day:
                print(f"{tag}\tRESUME\tlast_seen={seen[0]}\tlast_close={seen[1]:.0f}\t{tail}")
            elif seen[1] and abs(base - seen[1]) > 0.5:
                print(f"{tag}\tADJ\tprev_close={seen[1]:.0f}\tratio={seen[1] / base if base else 0:.4f}\t{tail}")
            last[code] = (bas_dd, close)
        for code in previous_day - today:
            print(f"{bas_dd}\t{code}\t-\tGONE\tlast_seen={last[code][0]}")
        previous_day = today
        first_day = False
    print(f"SUMMARY\tchecked={checked}\tfluc_mismatched={mismatched}\tzero_volume_rows={zero_volume}")


MARKET_APIS = ("sto/stk_bydd_trd", "sto/ksq_bydd_trd", "sto/knx_bydd_trd")


def first_trading_day(api, year, month):
    """그 달 첫 거래일(응답 행이 있는 첫 평일)과 행을 돌려준다."""
    for day in range(1, 11):
        bas_dd = f"{year:04d}{month:02d}{day:02d}"
        if dt.datetime.strptime(bas_dd, "%Y%m%d").weekday() >= 5:
            continue
        status, body, _ = fetch(api, bas_dd)
        if status == 200 and rows(body):
            return bas_dd, rows(body)
    return None, []


def cmd_history(start_month, end_month):
    """월 첫 거래일 스냅샷으로 종목별 (날짜, 시장) 이력을 만든다.

    GONE: 마지막 스냅샷에 없는 종목(상장폐지 후보). 마지막으로 보인 날과 시장
    MOVE: 시장 구분이 바뀐 종목. 바뀌기 전 마지막 스냅샷과 바뀐 뒤 첫 스냅샷
    """
    year, month = int(start_month[:4]), int(start_month[4:])
    last_year, last_month = int(end_month[:4]), int(end_month[4:])
    history = {}
    names = {}
    dates = []
    while (year, month) <= (last_year, last_month):
        snapshot_date = None
        for api in MARKET_APIS:
            bas_dd, items = first_trading_day(api, year, month)
            if bas_dd is None:
                continue
            snapshot_date = bas_dd
            for item in items:
                history.setdefault(item["ISU_CD"], []).append((bas_dd, item["MKT_NM"]))
                names[item["ISU_CD"]] = item["ISU_NM"]
        if snapshot_date:
            dates.append(snapshot_date)
            print(f"SNAPSHOT\t{snapshot_date}")
        month += 1
        if month > 12:
            year, month = year + 1, 1
    latest = dates[-1]
    gone_by_year = {}
    for code, points in sorted(history.items()):
        points.sort()
        for (before_date, before_market), (after_date, after_market) in zip(points, points[1:]):
            if before_market != after_market:
                print(f"MOVE\t{code}\t{names[code]}\t{before_market}@{before_date}\t{after_market}@{after_date}")
        last_date, last_market = points[-1]
        if last_date != latest:
            gone_by_year[last_date[:4]] = gone_by_year.get(last_date[:4], 0) + 1
            print(f"GONE\t{code}\t{names[code]}\t{last_market}\tfirst={points[0][0]}\tlast={last_date}")
    print("GONE_BY_LAST_YEAR\t" + ",".join(f"{y}={n}" for y, n in sorted(gone_by_year.items())))


def cmd_presence(api, start, end, codes):
    """종목별로 날짜마다 응답에 있는지, 종가, 전일대비, 거래량을 출력한다."""
    wanted = set(codes.split(","))
    for bas_dd in weekdays(start, end):
        status, body, _ = fetch(api, bas_dd)
        items = rows(body) if status == 200 else []
        if not items:
            continue
        found = {item["ISU_CD"]: item for item in items if item["ISU_CD"] in wanted}
        for code in sorted(wanted):
            item = found.get(code)
            if item is None:
                print(f"{bas_dd}\t{code}\tABSENT\ttotal_rows={len(items)}")
            else:
                print(f"{bas_dd}\t{code}\t{item['ISU_NM']}\t{item['MKT_NM']}\tclose={item['TDD_CLSPRC']}"
                      f"\tchange={item['CMPPREVDD_PRC']}\tfluc={item['FLUC_RT']}\tvol={item['ACC_TRDVOL']}"
                      f"\tshares={item['LIST_SHRS']}")


def cmd_watch(api, bas_dd, until, interval_minutes):
    """bas_dd 데이터가 처음 생기는 시각을 잰다. until(HH:MM)까지 interval_minutes 간격으로 조회한다 (REQ-STAT-26)."""
    deadline = dt.datetime.combine(dt.date.today(), dt.datetime.strptime(until, "%H:%M").time())
    while True:
        status, body, elapsed = fetch(api, bas_dd, use_cache=False)
        count = len(rows(body)) if status == 200 else -1
        now = dt.datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        print(f"{now}\tbasDd={bas_dd}\tstatus={status}\trows={count}\telapsed={elapsed:.2f}s", flush=True)
        if count > 0:
            print(f"FIRST_AVAILABLE\t{now}")
            return
        if dt.datetime.now() >= deadline:
            print("NOT_AVAILABLE_BY\t" + until)
            return
        time.sleep(int(interval_minutes) * 60)


def cmd_record(api, bas_dd, codes, out):
    status, body, _ = fetch(api, bas_dd)
    if status != 200:
        sys.exit(f"status={status}")
    wanted = set(codes.split(","))
    picked = [item for item in rows(body) if item.get("ISU_CD") in wanted or item.get("ISU_SRT_CD") in wanted
              or item.get("IDX_NM") in wanted]
    text = json.dumps({"OutBlock_1": picked}, ensure_ascii=False, indent=2)
    if api_key() in text:
        sys.exit("녹화 응답에 인증 값이 들어 있다. 쓰지 않는다")
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        f.write(text + "\n")
    print(f"{out}: {len(picked)} rows")


def main(argv):
    sys.stdout.reconfigure(encoding="utf-8")
    if len(argv) < 3:
        sys.exit(__doc__)
    command = argv[1]
    if command == "get":
        cmd_get(argv[2], argv[3])
    elif command == "scan":
        cmd_scan(argv[2], argv[3], argv[4])
    elif command == "adjust":
        cmd_adjust(argv[2], argv[3], argv[4])
    elif command == "record":
        cmd_record(argv[2], argv[3], argv[4], argv[5])
    elif command == "history":
        cmd_history(argv[2], argv[3])
    elif command == "presence":
        cmd_presence(argv[2], argv[3], argv[4], argv[5])
    elif command == "watch":
        cmd_watch(argv[2], argv[3], argv[4], argv[5])
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main(sys.argv)
