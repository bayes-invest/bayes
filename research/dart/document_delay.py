"""새 공시가 목록에 나온 뒤 원문을 받을 수 있을 때까지의 시간 측정 (#91).

인증키는 환경변수 DART_API_KEY에서만 읽는다. 키와 요청 URL은 출력하거나 파일에 쓰지 않는다.
기록은 환경변수 DART_CACHE_DIR(레포 밖)에 날짜별 파일로 남긴다. 원문은 저장하지 않는다.
중간에 꺼져도 같은 명령으로 다시 켜면 이어서 잰다. 컴퓨터가 절전에 들어가면 재지 못한다.

사용 예:
  python -I research/dart/document_delay.py watch 20:00
  python -I research/dart/document_delay.py report 20270104
"""

import collections
import datetime as dt
import http.client
import json
import os
import re
import statistics
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

# -I로 실행하면 스크립트 폴더가 import 경로에서 빠진다
sys.path.insert(0, os.path.dirname(os.path.realpath(__file__)))

from dart_probe import BASE_URL, REPO_ROOT, cache_path  # noqa: E402

KST = dt.timezone(dt.timedelta(hours=9))
TYPE_SQL = os.path.join(REPO_ROOT, "backend", "src", "main", "resources", "db", "migration", "V4__classifier.sql")
LISTED = ("Y", "K")

POLL_SECONDS = 30
FULL_SCAN_SECONDS = 600
PAUSE_SECONDS = 0.15
# 하루 기준. 다시 켜도 기록 파일에 남긴 수부터 이어서 센다
CALL_LIMIT = 12_000
PAGE_COUNT = 100

READY = "ready"
NO_DATA = "013"
FATAL = ("010", "011", "012", "020", "901")

# 목록에 언제 나왔는지 이보다 넓게만 알면 집계에서 뺀다
MAX_GAP_SECONDS = 120
# 서비스의 마지막 재시도는 수집 14~19분 뒤다 (4분 넘게 멈춘 공시를 5분마다 3번, application.yml classifier.recovery)
LAST_RETRY_SECONDS = 14 * 60


class Stop(Exception):
    """더 불러도 소용없는 응답이나 호출 한도."""


def type_patterns(sql):
    """유형 정규식의 출처는 V4 마이그레이션 하나다."""
    rows = re.findall(r"\('([A-Z_]+)', '[^']+',\s*'([^']+)', (?:true|false)\)", sql)
    return {code: re.compile(regex) for code, regex in rows}


def classify(report_nm, patterns):
    name = re.sub(r"\s+", "", report_nm)
    matched = [code for code, pattern in patterns.items() if pattern.search(name)]
    return matched[0] if len(matched) == 1 else None


def retry_wait(elapsed):
    """목록에 나온 뒤 지난 시간에 따라 다음 확인까지 기다릴 시간(초)."""
    if elapsed < 600:
        return 30
    return 60 if elapsed < 3600 else 300


def document_result(body):
    if body[:2] == b"PK":
        return READY
    status = re.search(rb"<status>(\d{3})</status>", body[:2000])
    return status.group(1).decode() if status else "unknown"


class Dart:
    def __init__(self, calls=0):
        self.key = os.environ.get("DART_API_KEY", "")
        if not self.key:
            sys.exit("DART_API_KEY 환경변수가 없다")
        self.calls = calls

    def get(self, endpoint, params):
        """응답 본문. 연결 실패는 None이다. 예외에는 URL이 들어갈 수 있어 남기지 않는다."""
        if self.calls >= CALL_LIMIT:
            raise Stop("호출 한도 " + str(CALL_LIMIT))
        self.calls += 1
        url = BASE_URL + endpoint + "?" + urllib.parse.urlencode({"crtfc_key": self.key, **params})
        try:
            with urllib.request.urlopen(url, timeout=30) as response:
                return response.read()
        except (urllib.error.URLError, OSError, http.client.HTTPException):
            return None
        finally:
            time.sleep(PAUSE_SECONDS)

    def page(self, day, number):
        """(행, 전체 페이지 수). 받지 못했으면 None이다."""
        body = self.get("list.json", {"bgn_de": day, "end_de": day, "sort": "date", "sort_mth": "desc",
                                      "page_no": number, "page_count": PAGE_COUNT})
        try:
            data = json.loads(body) if body else {}
        except ValueError:
            return None
        status = data.get("status")
        if status in FATAL:
            raise Stop("DART status " + status)
        if status == NO_DATA:
            return [], 0
        return (data["list"], data["total_page"]) if status == "000" else None

    def document(self, rcept_no):
        body = self.get("document.xml", {"rcept_no": rcept_no})
        result = document_result(body) if body else "connection"
        if result in FATAL:
            raise Stop("DART status " + result)
        return result


class Watch:
    """목록과 원문을 번갈아 확인한다. 시각은 초 단위 epoch다."""

    def __init__(self, dart, day, patterns, record, events=()):
        self.dart, self.day, self.patterns, self.record = dart, day, patterns, record
        self.seen = set()
        self.waiting = {}
        self.last_poll = self.last_full = None
        for e in events:
            if e["event"] == "listed":
                self.seen.add(e["rcept_no"])
                if e["type"] and e["gap"] is not None:
                    self.waiting[e["rcept_no"]] = [e["at"], 0]
            elif e["event"] == "document" and e["result"] == READY:
                self.waiting.pop(e["rcept_no"], None)

    def poll(self, now):
        full = self.last_full is None or now - self.last_full >= FULL_SCAN_SECONDS
        number, total, quiet = 1, 1, False
        found = []
        while number <= total and (full or not quiet):
            page = self.dart.page(self.day, number)
            if page is None:
                return  # 본 것으로 치지 않고 다음 차례에 다시 읽는다
            rows, total = page
            fresh = [r for r in rows if r["rcept_no"] not in self.seen]
            # 새 공시가 없는 페이지 뒤는 전체를 훑을 때만 본다. 그만큼 나온 시각을 넓게만 안다
            before = self.last_full if quiet else self.last_poll
            found += [(r, None if before is None else now - before) for r in fresh]
            quiet = quiet or not fresh
            number += 1
        for row, gap in found:
            if row["rcept_no"] in self.seen:
                continue
            self.seen.add(row["rcept_no"])
            code = classify(row["report_nm"], self.patterns) if row["corp_cls"] in LISTED else None
            self.record({"event": "listed", "at": now, "rcept_no": row["rcept_no"], "type": code, "gap": gap})
            if code and gap is not None:
                self.waiting[row["rcept_no"]] = [now, now]
        self.last_poll = now
        if full:
            self.last_full = now

    def check_documents(self, clock):
        for rcept_no, (listed_at, due) in list(self.waiting.items()):
            if clock() < due:
                continue
            result = self.dart.document(rcept_no)
            now = clock()
            self.record({"event": "document", "at": now, "rcept_no": rcept_no, "result": result})
            if result == READY:
                del self.waiting[rcept_no]
            else:
                self.waiting[rcept_no][1] = now + retry_wait(now - listed_at)


def summarize(events):
    """잰 공시마다 걸린 시간의 범위(초)를 구한다. 목록에 나온 때는 직전 확인과 이번 확인 사이다."""
    listed = {e["rcept_no"]: e for e in events if e["event"] == "listed" and e["type"]}
    tries = collections.defaultdict(list)
    for e in events:
        if e["event"] == "document":
            tries[e["rcept_no"]].append(e)
    measured, skipped = [], 0
    for rcept_no, row in listed.items():
        if row["gap"] is None or row["gap"] > MAX_GAP_SECONDS or not tries[rcept_no]:
            skipped += 1
            continue
        results = [t["result"] for t in tries[rcept_no]]
        ready = next((t["at"] for t in tries[rcept_no] if t["result"] == READY), None)
        measured.append({
            "rcept_no": rcept_no, "type": row["type"], "first_try": results[0] == READY,
            "least": None if ready is None else ready - row["at"],
            "most": None if ready is None else ready - row["at"] + row["gap"],
            "not_ready": [r for r in results if r != READY],
            "watched": tries[rcept_no][-1]["at"] - row["at"],
        })
    return measured, skipped


def report(events):
    measured, skipped = summarize(events)
    print("잰 공시 %d건, 나온 시각을 몰라 뺀 공시 %d건" % (len(measured), skipped))
    for code in sorted({m["type"] for m in measured}):
        rows = [m for m in measured if m["type"] == code]
        delays = [m["most"] for m in rows if m["most"] is not None]
        line = "%-16s %3d건, 바로 받음 %3d건" % (code, len(rows), sum(m["first_try"] for m in rows))
        if delays:
            line += ", 걸린 시간 최대 중앙값 %.1f분, 가장 긴 것 %.1f분" % (statistics.median(delays) / 60, max(delays) / 60)
        print(line)
    statuses = collections.Counter(r for m in measured for r in m["not_ready"])
    print("받지 못했을 때의 응답:", dict(sorted(statuses.items())) or "없음")
    for m in sorted(measured, key=lambda m: m["rcept_no"]):
        if m["least"] is None:
            print("  끝내 못 받음", m["rcept_no"], m["type"], "%.0f분 동안 확인, 마지막 응답 %s" % (
                m["watched"] / 60, m["not_ready"][-1]))
        elif m["most"] > LAST_RETRY_SECONDS:
            print("  재시도보다 늦을 수 있음", m["rcept_no"], m["type"], "%.1f~%.1f분" % (
                m["least"] / 60, m["most"] / 60))


def log_path(day):
    return cache_path("document_delay_" + day + ".jsonl")


def parse_events(lines):
    events = []
    for line in lines:
        try:
            events.append(json.loads(line))
        except ValueError:
            pass  # 쓰다가 꺼져 잘린 줄이나 빈 줄
    return events


def used_calls(events):
    return max((e["total"] for e in events if e["event"] == "calls"), default=0)


def read_events(day):
    if not os.path.exists(log_path(day)):
        return []
    with open(log_path(day), encoding="utf-8") as f:
        return parse_events(f)


def watch(until):
    start = dt.datetime.now(KST)
    hour, minute = map(int, until.split(":"))
    end = start.replace(hour=hour, minute=minute, second=0, microsecond=0).timestamp()
    day = start.strftime("%Y%m%d")
    with open(TYPE_SQL, encoding="utf-8") as f:
        patterns = type_patterns(f.read())
    past = read_events(day)
    dart = Dart(used_calls(past))
    with open(log_path(day), "a", encoding="utf-8") as log:
        log.write("\n")  # 잘린 줄 뒤에 이어 붙지 않게 새 줄에서 시작한다

        def record(event):
            log.write(json.dumps(event) + "\n")
            log.flush()

        state = Watch(dart, day, patterns, record, past)
        print("%s 시작, %s까지. 유형 %d개" % (start.strftime("%H:%M"), until, len(patterns)), flush=True)
        next_note = 0
        try:
            while time.time() < end:
                began = time.time()
                try:
                    state.poll(began)
                    state.check_documents(time.time)
                finally:
                    record({"event": "calls", "at": time.time(), "total": dart.calls})
                if began >= next_note:
                    print("%s 목록 %d건, 원문 기다림 %d건, 호출 %d회" % (
                        dt.datetime.now(KST).strftime("%H:%M"), len(state.seen), len(state.waiting), dart.calls), flush=True)
                    next_note = began + FULL_SCAN_SECONDS
                time.sleep(max(0, min(began + POLL_SECONDS, end) - time.time()))
        except Stop as e:
            print("멈춤:", e)
        except KeyboardInterrupt:
            print("직접 멈춤")
    report(read_events(day))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    if len(sys.argv) == 3 and sys.argv[1] == "watch" and re.fullmatch(r"([01]\d|2[0-3]):[0-5]\d", sys.argv[2]):
        watch(sys.argv[2])
    elif len(sys.argv) == 3 and sys.argv[1] == "report" and re.fullmatch(r"\d{8}", sys.argv[2]):
        report(read_events(sys.argv[2]))
    else:
        sys.exit(__doc__)
