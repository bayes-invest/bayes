# 외부 스킬

레포에 복사해 둔 외부 스킬의 출처다. 내용을 고치지 않고, 올릴 때는 원본의 새 커밋을 검토한 뒤 통째로 바꾼다.

| 스킬 | 출처 | 커밋 | 라이선스 |
|---|---|---|---|
| `react-best-practices`, `composition-patterns`, `web-design-guidelines` | https://github.com/vercel-labs/agent-skills | `18e8440f8e9eebe072fe1617bf19af957e942a97` | MIT (원본 README) |

이 스킬의 조언이 `.claude/rules/`나 추적표와 다르면 우리 규칙이 우선한다. 문구 제안은 받지 않는다 (`frontend.md` 문구).

impeccable(디자인, Apache-2.0)은 용량이 커서 레포에 넣지 않고 `~/.claude/skills/impeccable`에 둔다(4.13.20, 커밋 `ffe5389fa7e3e17b82239604f6837ea1b15e47d6`). 훅은 설치하지 않는다. 원격 측정은 `.claude/settings.json`의 `IMPECCABLE_NO_TELEMETRY`로 끈다 (PLAN-66 D2). 작업 폴더 `.impeccable/`은 커밋하지 않는다.

디자인 스킬은 impeccable 하나만 쓴다 (#73). 같은 과제로 hallmark와 비교해 정했고, 고른 부분을 합쳐 `docs/design/mockups/disclosure-detail.html`을 만들었다. `web-design-guidelines`는 design-reviewer가 점검 기준으로 읽는다.

`check-design.sh`는 Google의 `@google/design.md` 0.5.0(Apache-2.0)을 npx로 실행한다. 버전을 고정하고 설치 스크립트는 끈다.
