#!/usr/bin/env python3
"""추적표와 열린 질문을 Notion의 자동 생성 페이지에 통째로 다시 쓴다 (sync-notion.yml이 부른다).

  python3 harness/scripts/sync-notion.py            부모 페이지 아래 두 페이지를 찾아(없으면 만들어) 다시 쓴다
  python3 harness/scripts/sync-notion.py --dry-run  변환만 하고 블록 수를 출력한다 (Notion 호출 없음)
  python3 harness/scripts/sync-notion.py log-pr [--dry-run]
      머지된 PR 하나를 진행사항 DB에 한 행으로 남긴다. PR 정보는 GITHUB_EVENT_PATH에서 읽는다.
      같은 PR 행이 이미 있으면 새로 만들지 않고 그 행을 갱신한다.

환경변수: NOTION_TOKEN, NOTION_PARENT_PAGE_ID, NOTION_PROGRESS_DB_ID (GitHub Secrets, secret-convention.md)
방향은 레포 → Notion 한쪽이다. Notion의 두 페이지는 직접 고치지 않는다 (.claude/spec/README.md).
표준 라이브러리만 쓴다. 토큰은 출력하지 않는다.
"""
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone

API = "https://api.notion.com/v1"
NOTION_VERSION = "2022-06-28"
PAGES = [
    (".claude/spec/requirements.md", "요구사항 추적표"),
    (".claude/spec/open-questions.md", "열린 질문"),
]

TEXT_LIMIT = 2000      # rich_text 한 조각의 글자 수 한도
CHILDREN_LIMIT = 100   # children 배열 한 개의 블록 수 한도
REQUEST_BLOCKS = 900   # 요청 한 번의 전체 블록 수 한도(1000)보다 여유 있게
REQUEST_BYTES = 400_000  # 요청 본문 한도(500KB)보다 여유 있게
MAX_WAIT = 30          # 재시도 대기(Retry-After 포함)의 상한(초)
KEEP_TYPES = ("child_page", "child_database")  # 지우면 하위 페이지가 통째로 사라진다

CODE_LANGS = {"java", "sql", "bash", "python", "json", "yaml", "mermaid", "kotlin", "xml", "html", "shell"}
INLINE = re.compile(r"`([^`]+)`|\*\*(.+?)\*\*|\[([^\]]+)\]\((https?://[^)\s]+)\)")


# ── 마크다운 → Notion 블록 ─────────────────────────────────

def text_obj(content, code=False, bold=False, link=None):
    out = []
    for i in range(0, len(content), TEXT_LIMIT):
        obj = {"type": "text", "text": {"content": content[i:i + TEXT_LIMIT]}}
        if link:
            obj["text"]["link"] = {"url": link}
        if code or bold:
            obj["annotations"] = {"code": code, "bold": bold}
        out.append(obj)
    return out


def rich(text):
    out, pos = [], 0
    for m in INLINE.finditer(text):
        if m.start() > pos:
            out += text_obj(text[pos:m.start()])
        if m.group(1) is not None:
            out += text_obj(m.group(1), code=True)
        elif m.group(2) is not None:
            out += text_obj(m.group(2), bold=True)
        else:
            out += text_obj(m.group(3), link=m.group(4))
        pos = m.end()
    if pos < len(text):
        out += text_obj(text[pos:])
    return out


def block(kind, text, **extra):
    return {"object": "block", "type": kind, kind: {"rich_text": rich(text), **extra}}


def split_row(line):
    """표의 한 줄을 칸으로 나눈다. 백틱 안의 |와 \\|는 구분자로 보지 않는다."""
    cells, cur, in_code, i = [], "", False, 0
    s = line.strip()
    if s.startswith("|"):
        s = s[1:]
    if s.endswith("|") and not s.endswith("\\|"):
        s = s[:-1]
    while i < len(s):
        ch = s[i]
        if ch == "\\" and i + 1 < len(s) and s[i + 1] == "|":
            cur += "|"
            i += 2
            continue
        if ch == "`":
            in_code = not in_code
        if ch == "|" and not in_code:
            cells.append(cur.strip())
            cur = ""
        else:
            cur += ch
        i += 1
    cells.append(cur.strip())
    return cells


def table_block(rows):
    width = max(len(r) for r in rows)
    children = [
        {"object": "block", "type": "table_row",
         "table_row": {"cells": [rich(c) for c in r + [""] * (width - len(r))]}}
        for r in rows
    ]
    return {"object": "block", "type": "table",
            "table": {"table_width": width, "has_column_header": True, "has_row_header": False,
                      "children": children}}


LIST_RE = re.compile(r"^(\s*)([-*]|\d+\.)\s+(.*)$")
HEADING_RE = re.compile(r"^(#{1,6})\s+(.*)$")
TABLE_SEP_RE = re.compile(r"^\s*\|?\s*:?-{3,}")


def is_plain(line):
    s = line.strip()
    return bool(s) and not (s.startswith(("#", ">", "|", "```", "<!--")) or LIST_RE.match(line)
                            or re.fullmatch(r"-{3,}", s))


def to_blocks(md):
    lines = md.replace("\r\n", "\n").split("\n")
    if lines and lines[0].strip() == "---":            # 프론트매터
        end = next((k for k in range(1, len(lines)) if lines[k].strip() == "---"), 0)
        lines = lines[end + 1:]

    blocks, i, last_item = [], 0, None
    while i < len(lines):
        line = lines[i]
        s = line.strip()

        m = LIST_RE.match(line)
        if m:
            kind = "numbered_list_item" if m.group(2)[0].isdigit() else "bulleted_list_item"
            item = block(kind, m.group(3))
            if m.group(1) and last_item is not None:   # 들여쓴 항목은 바로 위 항목의 자식 (한 단계만)
                last_item[last_item["type"]].setdefault("children", []).append(item)
            else:
                blocks.append(item)
                last_item = item
            i += 1
            continue
        last_item = None

        if not s:
            i += 1
        elif s.startswith("<!--"):                     # 주석(예시 형식)은 올리지 않는다
            while i < len(lines) and "-->" not in lines[i]:
                i += 1
            i += 1
        elif s.startswith("```"):
            lang = s[3:].strip().lower()
            body = []
            i += 1
            while i < len(lines) and not lines[i].strip().startswith("```"):
                body.append(lines[i])
                i += 1
            i += 1
            blocks.append({"object": "block", "type": "code", "code": {
                "rich_text": text_obj("\n".join(body)),
                "language": lang if lang in CODE_LANGS else "plain text"}})
        elif HEADING_RE.match(s):
            h = HEADING_RE.match(s)
            blocks.append(block(f"heading_{min(len(h.group(1)), 3)}", h.group(2)))
            i += 1
        elif re.fullmatch(r"-{3,}", s):
            blocks.append({"object": "block", "type": "divider", "divider": {}})
            i += 1
        elif s.startswith("|") and i + 1 < len(lines) and TABLE_SEP_RE.match(lines[i + 1]):
            rows = [split_row(s)]
            i += 2
            while i < len(lines) and lines[i].strip().startswith("|"):
                rows.append(split_row(lines[i]))
                i += 1
            blocks.append(table_block(rows))
        elif s.startswith(">"):
            quote = []
            while i < len(lines) and lines[i].strip().startswith(">"):
                quote.append(re.sub(r"^>\s?", "", lines[i].strip()))
                i += 1
            blocks.append(block("quote", "\n".join(quote)))
        else:
            para = []
            while i < len(lines) and (not para or is_plain(lines[i])):   # 첫 줄은 무조건 소비해 멈추지 않게 한다
                para.append(lines[i].strip())
                i += 1
            blocks.append(block("paragraph", "\n".join(para)))
    return blocks


def notice(path):
    sha = os.environ.get("GITHUB_SHA", "")[:7]
    text = f"자동 생성 페이지다. 직접 고치지 않는다. 원본: `{path}`" + (f" (`{sha}`)" if sha else "")
    return block("callout", text, icon={"type": "emoji", "emoji": "🤖"})


# ── Notion API ────────────────────────────────────────────

def call(method, path, token, body=None):
    data = json.dumps(body, ensure_ascii=False).encode() if body is not None else None
    for attempt in range(5):
        req = urllib.request.Request(API + path, data=data, method=method, headers={
            "Authorization": f"Bearer {token}",
            "Notion-Version": NOTION_VERSION,
            "Content-Type": "application/json",
        })
        try:
            with urllib.request.urlopen(req, timeout=30) as res:
                return json.load(res)
        except urllib.error.HTTPError as e:
            if attempt < 4 and (e.code in (409, 429) or e.code >= 500):
                time.sleep(min(float(e.headers.get("Retry-After") or 2 ** attempt), MAX_WAIT))
                continue
            detail = e.read().decode("utf-8", "replace")[:500]
            sys.exit(f"sync-notion: {method} {path} 실패 ({e.code}): {detail}")
        except urllib.error.URLError as e:
            if attempt < 4:
                time.sleep(2 ** attempt)
                continue
            sys.exit(f"sync-notion: {method} {path} 연결 실패: {e.reason}")


def children(block_id, token):
    cursor = None
    while True:
        q = f"?page_size=100&start_cursor={cursor}" if cursor else "?page_size=100"
        res = call("GET", f"/blocks/{block_id}/children{q}", token)
        yield from res["results"]
        if not res.get("has_more"):
            return
        cursor = res["next_cursor"]


def find_or_create_page(parent_id, title, token):
    for b in children(parent_id, token):
        if b["type"] == "child_page" and b["child_page"]["title"] == title:
            return b["id"]
    res = call("POST", "/pages", token, {
        "parent": {"page_id": parent_id},
        "properties": {"title": {"title": text_obj(title)}},
    })
    print(f"sync-notion: '{title}' 페이지를 새로 만들었습니다")
    return res["id"]


def clear(page_id, token):
    for b in list(children(page_id, token)):
        if b["type"] in KEEP_TYPES:
            print(f"sync-notion: 하위 {b['type']}는 지우지 않고 남깁니다")
            continue
        call("DELETE", f"/blocks/{b['id']}", token)


def append(parent_id, blocks, token):
    return call("PATCH", f"/blocks/{parent_id}/children", token, {"children": blocks})["results"]


def write(page_id, blocks, token):
    batch, size, nbytes = [], 0, 0

    def flush():
        nonlocal batch, size, nbytes
        res = append(page_id, batch, token) if batch else []
        batch, size, nbytes = [], 0, 0
        return res

    for b in blocks:
        rest = []
        if b["type"] == "table" and len(b["table"]["children"]) > CHILDREN_LIMIT:
            rows = b["table"]["children"]
            b = {**b, "table": {**b["table"], "children": rows[:CHILDREN_LIMIT]}}
            rest = rows[CHILDREN_LIMIT:]
        n = 1 + len(b[b["type"]].get("children", []))
        nb = len(json.dumps(b, ensure_ascii=False).encode())
        if len(batch) == CHILDREN_LIMIT or size + n > REQUEST_BLOCKS or (batch and nbytes + nb > REQUEST_BYTES):
            flush()
        batch.append(b)
        size += n
        nbytes += nb
        if rest:                                       # 100행을 넘는 표는 만든 뒤 남은 행을 이어 붙인다
            table_id = flush()[-1]["id"]
            for k in range(0, len(rest), CHILDREN_LIMIT):
                append(table_id, rest[k:k + CHILDREN_LIMIT], token)
    flush()


# ── 진행사항 DB (머지된 PR → 한 행) ────────────────────────

PROP_REQ, PROP_DATE, PROP_PR = "REQ", "날짜", "PR"
REQ_RE = re.compile(r"(?<![A-Za-z0-9-])REQ-[A-Z]{2,10}-[0-9]{1,4}(?![A-Za-z0-9-])")   # 옵션 이름 한도(100자)를 넘지 않게 제한
KST = timezone(timedelta(hours=9))


def pr_entry():
    path = os.environ.get("GITHUB_EVENT_PATH", "")
    if not os.path.isfile(path):
        sys.exit("sync-notion: GITHUB_EVENT_PATH가 없습니다 (pull_request 이벤트에서 실행하세요)")
    with open(path, encoding="utf-8") as f:
        pr = json.load(f).get("pull_request") or {}
    if not pr.get("merged"):
        return None
    merged = datetime.fromisoformat(pr["merged_at"].replace("Z", "+00:00")).astimezone(KST)
    body = re.sub(r"<!--.*?-->", "", pr.get("body") or "", flags=re.S)   # 템플릿 안내 주석의 예시는 뺀다
    return {
        "title": pr["title"],
        "date": merged.date().isoformat(),
        "reqs": sorted(set(REQ_RE.findall(f"{pr['title']}\n{body}"))),
        "url": pr["html_url"],
    }


def log_properties(schema, entry):
    """DB에 실제로 있는 속성만, 그 타입에 맞춰 채운다. 맞지 않는 속성은 건너뛰고 알린다."""
    props = {}
    for name, prop in schema.items():
        kind = prop["type"]
        if kind == "title":
            props[name] = {"title": text_obj(entry["title"])}
        elif name == PROP_DATE and kind == "date":
            props[name] = {"date": {"start": entry["date"]}}
        elif name == PROP_PR and kind == "url":
            props[name] = {"url": entry["url"]}
        elif name == PROP_REQ and kind == "multi_select":
            props[name] = {"multi_select": [{"name": r} for r in entry["reqs"]]}
        elif name == PROP_REQ and kind == "rich_text":
            props[name] = {"rich_text": text_obj(", ".join(entry["reqs"]))}
        elif name in (PROP_REQ, PROP_DATE, PROP_PR):
            print(f"sync-notion: '{name}' 속성의 타입({kind})이 맞지 않아 비워 둡니다")
    for name in (PROP_REQ, PROP_DATE, PROP_PR):
        if name not in schema:
            print(f"sync-notion: DB에 '{name}' 속성이 없어 건너뜁니다")
    return props


def log_pr(dry):
    entry = pr_entry()
    if entry is None:
        print("sync-notion: 머지되지 않은 PR이라 기록하지 않습니다")
        return
    print(f"sync-notion: {entry['date']} | {entry['title']} | REQ {', '.join(entry['reqs']) or '없음'}")
    if dry:
        return

    token = os.environ.get("NOTION_TOKEN", "")
    db = os.environ.get("NOTION_PROGRESS_DB_ID", "")
    if not token or not db:
        sys.exit("sync-notion: NOTION_TOKEN, NOTION_PROGRESS_DB_ID가 필요합니다")

    schema = call("GET", f"/databases/{db}", token)["properties"]
    if schema.get(PROP_PR, {}).get("type") != "url":   # 중복 기록을 막는 키라 없으면 멈춘다 (조용히 행이 늘지 않게)
        sys.exit(f"sync-notion: 진행사항 DB에 url 타입 '{PROP_PR}' 속성이 필요합니다 (중복 기록 방지 키)")
    props = log_properties(schema, entry)
    existing = call("POST", f"/databases/{db}/query", token, {   # 다시 실행해도 행이 늘지 않게 PR 주소로 찾는다
        "filter": {"property": PROP_PR, "url": {"equals": entry["url"]}}, "page_size": 1})["results"]
    if existing:
        call("PATCH", f"/pages/{existing[0]['id']}", token, {"properties": props})
        print("sync-notion: 이미 있는 행을 갱신했습니다")
    else:
        call("POST", "/pages", token, {"parent": {"database_id": db}, "properties": props})
        print("sync-notion: 진행사항 DB에 행을 추가했습니다")


# ── 진입점 ────────────────────────────────────────────────

def main():
    dry = "--dry-run" in sys.argv[1:]
    if "log-pr" in sys.argv[1:]:
        log_pr(dry)
        return
    docs = []
    for path, title in PAGES:
        if not os.path.isfile(path):
            sys.exit(f"sync-notion: {path} 없음 (레포 루트에서 실행하세요)")
        with open(path, encoding="utf-8") as f:
            blocks = [notice(path)] + to_blocks(f.read())
        rows = sum(len(b["table"]["children"]) - 1 for b in blocks if b["type"] == "table")
        print(f"sync-notion: {title} <- {path}: 블록 {len(blocks)}개, 표 행 {rows}개")
        docs.append((title, blocks))
    if dry:
        return

    token = os.environ.get("NOTION_TOKEN", "")
    parent = os.environ.get("NOTION_PARENT_PAGE_ID", "")
    if not token or not parent:
        sys.exit("sync-notion: NOTION_TOKEN, NOTION_PARENT_PAGE_ID가 필요합니다")

    # 변환을 모두 끝낸 뒤에 지운다. 쓰다가 실패하면 페이지가 비므로 다시 실행한다.
    for title, blocks in docs:
        page_id = find_or_create_page(parent, title, token)
        clear(page_id, token)
        write(page_id, blocks, token)
        print(f"sync-notion: '{title}' 다시 씀")


if __name__ == "__main__":
    main()
