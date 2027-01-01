import http.client

import pytest

from dart import document_delay as dd

pytestmark = pytest.mark.req("REQ-CLS-33", "REQ-BASE-48")

RIGHTS = "주요사항보고서(유상증자결정)"


def patterns():
    with open(dd.TYPE_SQL, encoding="utf-8") as f:
        return dd.type_patterns(f.read())


def row(no, name=RIGHTS, market="K"):
    return {"rcept_no": no, "report_nm": name, "corp_cls": market}


class FakeDart:
    def __init__(self, pages, documents=()):
        self.pages, self.documents, self.read = pages, list(documents), []

    def page(self, day, number):
        self.read.append(number)
        page = self.pages[number - 1]
        return None if page is None else (page, len(self.pages))

    def document(self, rcept_no):
        return self.documents.pop(0)


def watcher(dart, events=()):
    log = []
    return dd.Watch(dart, "20270104", patterns(), log.append, events), log


def test_유형_규칙은_마이그레이션의_7개를_읽는다():
    assert len(patterns()) == 7


@pytest.mark.parametrize("name, expected", [
    (RIGHTS, "RIGHTS_ISSUE"),
    ("[기재정정]주요사항보고서(전환사채권발행결정)", "CB_ISSUE"),
    ("단일판매ㆍ공급계약체결(자율공시)", "SUPPLY_CONTRACT"),
    ("단일판매ㆍ공급계약체결(자회사의 주요경영사항)", None),
    ("분기보고서 (2026.09)", None),
])
def test_서비스와_같은_규칙으로_유형을_고른다(name, expected):
    assert dd.classify(name, patterns()) == expected


@pytest.mark.parametrize("body, expected", [
    (b"PK\x03\x04", "ready"),
    (b"<result><status>014</status></result>", "014"),
    (b"<html>", "unknown"),
])
def test_원문_응답을_구분한다(body, expected):
    assert dd.document_result(body) == expected


def test_켜기_전에_나온_공시는_재지_않는다():
    watch, log = watcher(FakeDart([[row("1")]]))
    watch.poll(1000)
    assert log[0]["gap"] is None
    assert watch.waiting == {}


def test_켠_뒤에_나온_공시는_받을_때까지_다시_확인한다():
    dart = FakeDart([[row("1")]], ["014", "ready"])
    watch, log = watcher(dart)
    watch.poll(1000)
    dart.pages = [[row("2"), row("1")]]
    watch.poll(1030)
    watch.check_documents(lambda: 1031)
    watch.check_documents(lambda: 1050)
    watch.check_documents(lambda: 1061)
    assert [(e["at"], e["result"]) for e in log if e["event"] == "document"] == [(1031, "014"), (1061, "ready")]
    measured, skipped = dd.summarize(log)
    assert (measured[0]["least"], measured[0]["most"], skipped) == (31, 61, 1)


def test_비상장과_대상이_아닌_유형은_원문을_부르지_않는다():
    dart = FakeDart([[]])
    watch, _ = watcher(dart)
    watch.poll(1000)
    dart.pages = [[row("1", market="E"), row("2", name="분기보고서 (2026.09)")]]
    watch.poll(1030)
    assert watch.waiting == {}


def test_전체를_훑다가_뒤쪽에서_찾은_공시는_나온_시각을_넓게_잡는다():
    dart = FakeDart([[row("3")], [row("1")]])
    watch, log = watcher(dart)
    watch.poll(1000)
    dart.pages = [[row("3")], [row("2"), row("1")]]
    watch.poll(1030)
    assert dart.read == [1, 2, 1]
    watch.poll(1600)
    assert log[-1]["rcept_no"] == "2"
    assert log[-1]["gap"] == 600
    assert dd.summarize(log + [{"event": "document", "at": 1601, "rcept_no": "2", "result": "ready"}]) == ([], 3)


def test_목록을_끝까지_못_읽으면_본_것으로_치지_않는다():
    dart = FakeDart([[row("1")], None])
    watch, log = watcher(dart)
    watch.poll(1000)
    assert (log, watch.seen, watch.last_poll) == ([], set(), None)


def test_다시_켜면_받은_공시는_빼고_이어서_기다린다():
    events = [
        {"event": "listed", "at": 1000, "rcept_no": "1", "type": "CB_ISSUE", "gap": 30},
        {"event": "listed", "at": 1000, "rcept_no": "2", "type": "CB_ISSUE", "gap": 30},
        {"event": "listed", "at": 1000, "rcept_no": "3", "type": None, "gap": 30},
        {"event": "listed", "at": 1000, "rcept_no": "4", "type": "CB_ISSUE", "gap": None},
        {"event": "document", "at": 1001, "rcept_no": "1", "result": "ready"},
    ]
    watch, _ = watcher(FakeDart([[]]), events)
    assert set(watch.waiting) == {"2"}
    assert watch.seen == {"1", "2", "3", "4"}


@pytest.mark.parametrize("elapsed, expected", [(599, 30), (600, 60), (3599, 60), (3600, 300)])
def test_오래_걸릴수록_드물게_확인한다(elapsed, expected):
    assert dd.retry_wait(elapsed) == expected


@pytest.mark.parametrize("error", [http.client.IncompleteRead(b""), http.client.BadStatusLine(""), TimeoutError()])
def test_응답이_끊겨도_멈추지_않고_받지_못한_것으로_본다(monkeypatch, error):
    def broken(*args, **kwargs):
        raise error

    monkeypatch.setenv("DART_API_KEY", "TESTKEY")
    monkeypatch.setattr(dd.urllib.request, "urlopen", broken)
    monkeypatch.setattr(dd, "PAUSE_SECONDS", 0)
    dart = dd.Dart()
    assert dart.page("20270104", 1) is None
    assert dart.document("1") == "connection"


def test_잘린_줄과_빈_줄은_건너뛰고_읽는다():
    lines = ['{"event": "calls", "total": 3}\n', '{"event": "lis', "\n", '{"event": "calls", "total": 5}\n']
    assert dd.used_calls(dd.parse_events(lines)) == 5


def test_다시_켜면_그날_쓴_호출_수부터_센다(monkeypatch):
    monkeypatch.setenv("DART_API_KEY", "TESTKEY")
    with pytest.raises(dd.Stop):
        dd.Dart(dd.CALL_LIMIT).get("list.json", {})
