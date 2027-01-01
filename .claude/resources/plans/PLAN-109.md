# [PLAN-109] 목록 화면의 PC 디자인 개선

> 이슈: #109 / 브랜치: feat/109-list-pc-design
> 요구사항: REQ-WEB-30, REQ-WEB-36, REQ-WEB-37, REQ-WEB-38, REQ-WEB-40, REQ-WEB-16 (동작은 그대로, 모양만 바뀐다)

## 목표
목록 화면의 넓은 분홍 바탕을 흰 바탕으로 바꾸고, PC에서 목록과 그래프를 좌우로 나눈다. 보조 글씨는 상세 화면까지 함께 또렷하게 한다.
모양의 기준은 `docs/design/mockups/disclosure-list.html`, `disclosure-list-empty.html`과 `docs/DESIGN.md`다.

## 영향 범위
- 신규: `frontend/src/lib/reading-row.ts` - 고정된 로고 줄이나 탭에 가려지지 않은 첫 줄 찾기
- 신규: `frontend/src/components/list-layout.tsx` - 제목, 옅은 판, 본문을 놓는 공통 틀(목록과 공시가 없는 날이 함께 쓴다)
- 수정: `page.tsx`, `disclosure-feed.tsx`, `no-disclosure-day.tsx`, `list-head.tsx`, `site-header.tsx`, `site-footer.tsx` - 배치와 고정
- 수정: `day-graph.tsx`, `type-tabs.tsx`, `disclosure-timeline.tsx`, `disclosure-row.tsx`, `month-calendar.tsx` - PC 모양, 설명 문구는 낭독기용으로만
- 수정: `load-failure.tsx`, `disclosure-paper.tsx` - 실패 화면. `notice-sheet.tsx`는 쓰는 곳이 없어지면 지운다
- 수정: `disclosure-summary.tsx`, `stat-section.tsx`, `stat-distribution.tsx` - 보조 글씨 굵기, 분포 설명은 낭독기용으로만
- 수정: `disclosure-unavailable.tsx`, `disclosure-not-found.tsx` - 404와 실패 화면의 바탕과 배치
- 수정: `globals.css`, `docs/DESIGN.md`, 확정 시안 (이 계획서와 함께 반영함)

## 구현 계획

1. **순수 로직**: `firstReadableRow(rowTops: number[], coveredUntil: number): number | null` - 가려진 높이 아래에 있는 첫 줄의 순서. 지금은 화면 맨 위(0)를 기준으로 삼아, 로고 줄이 고정되면 가려진 줄을 읽는 중으로 본다 (REQ-WEB-30)
2. **틀**: `ListLayout` - 휴대폰은 위쪽 띠 → 본문, PC는 좌우 절반. PC에서 로고 줄과 오른쪽 판 고정, 내렸을 때 선. 45rem보다 낮은 창은 고정하지 않음 (REQ-WEB-30, 38)
3. **목록**: 유형을 PC에서 세로 줄로(같은 버튼을 CSS로만 바꾼다), 유형을 고르면 첫 공시가 로고 줄 아래에 오도록 이동, 0.2초 나타남("동작 줄이기"면 없음) (REQ-WEB-36, 37)
4. **공시가 없는 날, 실패**: 같은 틀에 달력. 실패는 상자 하나. 상세의 404와 실패도 같은 모양 (REQ-WEB-30, 38, 40)
5. **글씨**: `ink-secondary`로 쓰는 글씨를 500으로. 상세 화면 포함

## 결정 필요
- [x] D1. **A로 결정, 시안 확정 (2027-01-01, `docs/design/mockups/disclosure-detail-unavailable.html`).** 상세의 404, 불러오기 실패 화면도 짙은 분홍 바탕(`panel-strong`)을 화면 전체에 쓴다. 목록만 바꾸면 이 두 화면만 예전 모습으로 남는다
  - A(추천): #109에서 함께 맞춘다. 시안을 먼저 보이고 확정한 뒤 구현한다
  - B: 그대로 두고 나중에 따로 한다

## 검증

> 먼저 테스트 확인: 완료 (2027-01-01)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-30 | 단위 | 먼저 | `frontend/src/lib/reading-row.test.ts` | 가려진 높이와 같으면 보이는 줄, 1px 위면 가려진 줄 / 맨 위 목록이면 null / 줄이 없으면 null |
| REQ-WEB-30 | 단위 | 먼저 | `frontend/src/components/load-failure.test.tsx` | 안내는 제목, 설명은 본문으로 나뉜다 |
| REQ-WEB-30 | 단위 | 먼저 | `frontend/src/app/page.test.tsx` | 오류 응답, 연결 실패에서 나뉜 안내를 보인다(기존 기대 문구를 확정 문구에 맞춤) |
| REQ-WEB-16, 37 | 단위 | 나중 | `frontend/src/components/disclosure-feed.test.tsx` | 그래프 설명이 낭독기에 남아 있다 |
| REQ-WEB-36 | 단위 | 나중 | `frontend/src/components/header-line.test.tsx` | 내렸을 때만 선이 보이고 맨 위로 돌아오면 사라진다 |
| REQ-WEB-36 | 단위 | 나중 | `frontend/src/components/disclosure-feed.test.tsx` | 유형을 고르면 그 유형만 보이고 건수가 그대로다(기존 테스트 유지) |
| REQ-WEB-40 | 단위 | 나중 | `frontend/src/app/d/[rceptNo]/unavailable.test.tsx` | 404와 실패의 안내, 링크가 그대로다(기존 테스트 유지) |
| REQ-WEB-30, 36, 38, 40 | 수동 | 나중 | 운영 빌드 + 목업 | 1920, 1280, 960, 390, 320px과 글자 200%, 낮은 창, 내렸을 때 오른쪽 판의 위치, 많은 날, 빈 날, 실패. 짧은 유형을 골라 내릴 것이 없을 때 로고 줄 아래에 선이 없고, 긴 목록을 내리면 선이 나타남 |

## Deviation Log
- 뼈대: `frontend/src/lib/reading-row.ts`
- `header-line.tsx`: 로고 줄 아래 선을 스크롤 연동 CSS 대신 내린 위치를 확인해 켜고 끈다 - 이유: 내린 상태에서 짧은 유형으로 바꾸면 CSS 방식은 선이 화면에 남는다. 확정 시안도 같이 고쳤다
- `page.tsx`: 브라우저의 스크롤 위치 지키기를 목록 화면 전체에서 끈다 - 이유: 바닥글을 기준으로 삼아 유형을 바꿀 때 맨 아래로 이동했다
- `list-head.tsx`, `notice-sheet.tsx`: `list-layout.tsx`로 합치고 지웠다 - 이유: 쓰는 곳이 없어졌다
- `list-layout.tsx`: 오른쪽 판의 아래 여백을 40px에서 24px로 줄였다 - 이유: 높이 720px 창에서 내용이 16px 넘쳤다
- `disclosure-unavailable.tsx`: 404와 실패 화면도 내렸을 때 로고 줄 아래에 선을 둔다 - 이유: 고정된 로고 줄 아래로 목록이 뚝 잘려 보인다
