"""OpenDART 상세 API와 공시 원문 확인 스크립트 (#84, PLAN-84).

인증키는 환경변수 DART_API_KEY에서만 읽는다. 키와 요청 URL은 출력하거나 파일에 쓰지 않는다.
원본 응답은 환경변수 DART_CACHE_DIR(레포 밖)에 저장하고 커밋하지 않는다. 이미 받은 응답은 다시 부르지 않는다.

사용 예:
  python -I research/dart/dart_probe.py fetch sample.csv
  python -I research/dart/dart_probe.py check sample.csv
"""

import collections
import csv
import datetime as dt
import html
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile

BASE_URL = "https://opendart.fss.or.kr/api/"
REPO_ROOT = os.path.normcase(os.path.realpath(os.path.join(os.path.dirname(__file__), "..", "..")))
PAUSE_SECONDS = 0.15
WIDE_DAYS = 730
DETAIL_API = {
    "RIGHTS_ISSUE": "piicDecsn",
    "CB_ISSUE": "cvbdIsDecsn",
    "BONUS_ISSUE": "fricDecsn",
    "BUYBACK": "tsstkAqDecsn",
    "MAJOR_STAKE": "majorstock",
}
TRUST_API = "tsstkAqTrctrCnsDecsn"
calls = 0


def cache_path(name):
    root = os.environ.get("DART_CACHE_DIR", "")
    if not root:
        sys.exit("DART_CACHE_DIR 환경변수로 원본 응답 저장 위치를 지정한다 (레포 밖)")
    # 원본에는 개인정보가 있고 레포는 공개다
    path = os.path.normcase(os.path.realpath(root))
    if path == REPO_ROOT or path.startswith(REPO_ROOT + os.sep):
        sys.exit("DART_CACHE_DIR는 레포 밖이어야 한다")
    os.makedirs(root, exist_ok=True)
    return os.path.join(root, name)


def request(endpoint, params):
    """응답 본문을 돌려준다. 예외에는 URL이 들어갈 수 있어 종류만 남긴다."""
    global calls
    key = os.environ.get("DART_API_KEY", "")
    if not key:
        sys.exit("DART_API_KEY 환경변수가 없다")
    url = BASE_URL + endpoint + "?" + urllib.parse.urlencode({"crtfc_key": key, **params})
    for attempt in range(3):
        calls += 1
        try:
            with urllib.request.urlopen(url, timeout=30) as response:
                body = response.read()
            time.sleep(PAUSE_SECONDS)
            if key.encode() in body:
                sys.exit("응답에 인증키가 들어 있어 저장하지 않는다: " + endpoint)
            return body
        except (urllib.error.URLError, TimeoutError, ConnectionError) as e:
            kind = type(e).__name__
            time.sleep(2 ** (attempt + 1))
    sys.exit("호출 실패 " + endpoint + " " + kind)


def cached(name, endpoint, params):
    path = cache_path(name)
    if os.path.exists(path):
        with open(path, "rb") as f:
            return f.read()
    body = request(endpoint, params)
    match = re.search(rb'"status"\s*:\s*"(\d{3})"|<status>(\d{3})</status>', body[:2000])
    status = (match.group(1) or match.group(2)).decode() if match else ""
    if status in ("010", "011", "012", "020", "800", "901"):
        sys.exit("DART status " + status)
    with open(path, "wb") as f:
        f.write(body)
    return body


def api_of(row):
    return TRUST_API if row["variant"] == "TRUST" else DETAIL_API.get(row["type_code"])


def detail(row, wide=False):
    """(status, 같은 접수번호의 행들, 전체 행)을 돌려준다."""
    api = api_of(row)
    params = {"corp_code": row["corp_code"]}
    name = api + "_" + row["corp_code"]
    if api != "majorstock":
        day = dt.datetime.strptime(row["rcept_dt"], "%Y%m%d").date()
        begin = day - dt.timedelta(days=WIDE_DAYS) if wide else day
        params.update(bgn_de=begin.strftime("%Y%m%d"), end_de=row["rcept_dt"])
        name += "_" + params["bgn_de"] + "_" + params["end_de"]
    body = json.loads(cached(name + ".json", api + ".json", params))
    rows = body.get("list", [])
    return body["status"], [r for r in rows if r.get("rcept_no") == row["rcept_no"]], rows


def fetch(sample):
    with open(sample, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    for row in rows:
        line = [row["purpose"], row["type_code"], row["variant"], row["rcept_no"],
                "정정" if row["is_correction"] == "t" else "원본"]
        if api_of(row):
            status, hit, total = detail(row)
            line.append("day=%s hit=%d/%d" % (status, len(hit), len(total)))
            if not hit and api_of(row) != "majorstock":
                status, hit, total = detail(row, wide=True)
                line.append("wide=%s hit=%d/%d" % (status, len(hit), len(total)))
        if row["type_code"] != "MAJOR_STAKE" or row["purpose"] == "main":
            body = cached("doc_" + row["rcept_no"] + ".bin", "document.xml", {"rcept_no": row["rcept_no"]})
            line.append("doc=%s %d" % ("zip" if body[:2] == b"PK" else body[:200].decode("utf-8", "replace"), len(body)))
        print(" ".join(line))
    print("호출 수", calls)


# 원문 칸의 코드(ACODE, AUNIT)와 같은 값의 API 필드
CODE_FIELDS = {
    "RIGHTS_ISSUE": {"CI_MTH": "ic_mthn", "FND_USE1": "fdpp_fclt", "FND_USE_SQ": "fdpp_bsninh", "FND_USE2": "fdpp_op",
                     "FND_USE_RD": "fdpp_dtrp", "ANC_ACQ_AMT": "fdpp_ocsa", "FND_USE3": "fdpp_etc"},
    "CB_ISSUE": {"ISSU_MTH": "bdis_mthn", "DNM_SUM": "bd_fta", "EXE_PRC": "cv_prc"},
    "BUYBACK": {"ACQ_OSTK_PRC": "aqpln_prc_ostk", "ACQ_ESTK_PRC": "aqpln_prc_estk"},
    "TRUST": {"SIG_PRC": "ctr_prc"},
    "BONUS_ISSUE": {"NEW_ASN_CST": "nstk_ascnt_ps_ostk", "NEW_ASN_PST": "nstk_ascnt_ps_estk"},
    "MAJOR_STAKE": {"RPT_DST1": None, "SUM_BMT_RT": None, "SUM_TMT_RT": "stkrt"},
}
# 거래소 공시(HTML)는 코드가 없어 라벨 오른쪽 칸을 읽는다
LABELS = {
    "SUPPLY_CONTRACT": {"amount": r"계약금액(총액)?\(원\)", "ratio": r"매출액대비\(%\)"},
    "STOCK_CANCEL": {"amount": r"4\.소각예정금액\(원\)", "shares": r"보통주식\(주\)"},
}


def document(row):
    with zipfile.ZipFile(cache_path("doc_" + row["rcept_no"] + ".bin")) as z:
        body = z.read(z.namelist()[0])
    try:
        return body.decode("utf-8")  # 선언된 인코딩과 실제가 다르다. 실제 바이트로 판단한다
    except UnicodeDecodeError:
        return body.decode("cp949")


def plain(fragment):
    text = html.unescape(re.sub(r"<[^>]+>|&cr;", " ", fragment))
    return re.sub(r"\s+", " ", text).strip()


def coded_values(text, codes):
    found = {}
    for attrs, body in re.findall(r"<T[EU]\b([^>]*)>(.*?)</T[EU]>", text, re.S):
        code = re.search(r'(?:ACODE|AUNIT)="([^"]+)"', attrs)
        if code and code.group(1) in codes:
            found.setdefault(code.group(1), plain(body))
    return found


def labeled_values(text, labels):
    # 정정공시는 앞에 정정 전후 표가 있어 같은 라벨이 먼저 나온다. 정정사항 표 뒤의 본문만 본다
    cells = [plain(c) for c in re.findall(r"<t[dh]\b[^>]*>(.*?)</t[dh]>", text, re.S | re.I)]
    start = max([i for i, c in enumerate(cells) if re.match(r"1\. ?(판매|소각할)", c)], default=0)
    found = {}
    for i in range(start, len(cells) - 1):
        for name, label in labels.items():
            if re.fullmatch(label, re.sub(r"\s+", "", cells[i])):
                found.setdefault(name, cells[i + 1])
    return found


def is_number(value):
    return bool(re.fullmatch(r"[\d,]+(\.\d+)?", value or ""))


def readable(row, values):
    kind = row["type_code"]
    if kind == "RIGHTS_ISSUE":
        return bool(values.get("CI_MTH")) and any(is_number(v) for k, v in values.items() if k != "CI_MTH")
    if kind == "CB_ISSUE":
        return bool(values.get("ISSU_MTH")) and is_number(values.get("DNM_SUM")) and is_number(values.get("EXE_PRC"))
    if kind == "BUYBACK":
        return any(is_number(v) for v in values.values())
    if kind == "BONUS_ISSUE":
        return any(is_number(v) for v in values.values())
    if kind == "MAJOR_STAKE":
        return bool(values.get("RPT_DST1")) and is_number(values.get("SUM_TMT_RT"))
    return all(is_number(values.get(name)) for name in LABELS[kind])


def check(sample):
    """원문에서 읽힌 건수, API와 값이 같은 건수, API에서 원본이 다른 접수번호로 바뀐 건수를 센다."""
    with open(sample, encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    read, same, replaced = collections.Counter(), collections.Counter(), collections.Counter()
    for row in rows:
        kind, key = row["type_code"], (row["purpose"], row["type_code"])
        if kind == "MAJOR_STAKE" and row["purpose"] != "main":
            continue
        text = document(row)
        codes = CODE_FIELDS.get("TRUST" if row["variant"] == "TRUST" else kind)
        values = coded_values(text, codes) if codes else labeled_values(text, LABELS[kind])
        ok = readable(row, values)
        read[key + ("읽힘" if ok else "실패",)] += 1
        if row["purpose"] == "main" or not ok:
            print(row["purpose"], kind, row["variant"], row["rcept_no"], row["is_correction"], values)
        if not api_of(row):
            continue
        _, hit, total = detail(row)
        if hit:
            for code, field in codes.items():
                if field and code in values:
                    equal = re.sub(r"\s", "", values[code]) == re.sub(r"\s", "", hit[0][field])
                    same[(kind, field, "같음" if equal else "다름")] += 1
                    if not equal:
                        print("  값 다름", row["rcept_no"], field, values[code], "/", hit[0][field])
        elif total and api_of(row) != "majorstock" and row["is_correction"] == "f":
            replaced[kind] += 1
            print("  대체됨", row["rcept_no"], "->", ",".join(r["rcept_no"] for r in total))
    for title, counter in (("원문 판독", read), ("API 값 비교", same), ("API에서 대체된 원본", replaced)):
        print(title)
        for key, count in sorted(counter.items()):
            print(" ", key, count)


if __name__ == "__main__":
    commands = {"fetch": fetch, "check": check}
    if len(sys.argv) != 3 or sys.argv[1] not in commands:
        sys.exit(__doc__)
    sys.stdout.reconfigure(encoding="utf-8")
    commands[sys.argv[1]](sys.argv[2])
