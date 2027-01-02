# [PLAN-117] 누를 때 밀리는 화면과 막대 눈금 수정

> 이슈: #117 / 브랜치: fix/117-screen-shift-and-bar-scale
> 요구사항: REQ-WEB-39, REQ-WEB-04, REQ-WEB-16, REQ-WEB-30, REQ-WEB-36, REQ-WEB-37, REQ-WEB-38

## 목표
눌렀을 때 누른 것만 바뀌고 나머지는 제자리에 있게 한다. 분포 막대는 어느 기간을 골라도 같은 길이가 같은 건수를 뜻하게 한다.

## 지금 상태에서 확인한 것
- 분포 막대는 기간마다 가장 많은 건수에 맞춘다. 당일 224건과 20일 뒤 109건이 모두 326px이다(1280px). 0건에도 `min-width: 2px` 막대가 남는다
- 시장 대비를 켜면 구간 이름이 %에서 %p로 길어져 막대 시작이 약 10px 밀린다
- PC 목록에서 유형을 고르면 스크롤 막대가 사라지며 오른쪽 판이 7.5~15px 밀린다
- 휴대폰 달력은 6주인 달에서 아래 내용이 38px 내려간다
- 도움말, 달력 버튼, 유형 줄(PC)은 가리킬 때와 누를 때 색이 같고, 기간 탭은 누르는 반응이 없다

## 영향 범위
- 수정: `frontend/src/components/stat-section.tsx` - 모든 기간의 최댓값 계산, 기간 탭 누름 색
- 수정: `frontend/src/components/stat-distribution.tsx`, `stat-distribution.module.css` - 공통 눈금, 0건 막대, 이름과 건수 칸의 자리
- 수정: `frontend/src/components/day-graph.tsx` - 말풍선 위치와 그 자리
- 수정: `frontend/src/components/disclosure-feed.tsx` - 나타나는 효과 제거
- 수정: `frontend/src/components/month-calendar.tsx` - 6주 자리, 버튼 누름 색
- 신규: `frontend/src/components/type-tabs.module.css` - 휴대폰에서 누르는 동안의 바탕
- 수정: `frontend/src/components/type-tabs.tsx`, `help.tsx` - 누름 색
- 수정: `frontend/src/app/globals.css` - 스크롤 막대 자리, 쓰지 않는 `appear` 움직임 제거
- 수정: `docs/DESIGN.md`, `docs/design/mockups/`, `requirements.md`

## 구현 계획
> 의존 방향 순서.

1. **공통 눈금**: `StatSection`이 통계가 있는 모든 기간과 시장 대비의 건수에서 최댓값 구간을 골라 `StatDistribution`에 넘긴다. 표본이 모자란 기간은 뺀다 (REQ-WEB-39, REQ-WEB-04)
2. **분포 표**: 0건이면 막대 요소를 그리지 않는다. 가장 긴 구간 이름과 건수를 보이지 않는 글자로 겹쳐 칸 너비를 고정한다. 글자를 키워 막대가 아래 줄로 내려간 배치에서는 겹치지 않는다 (REQ-WEB-39, REQ-WEB-16)
3. **달력**: 모든 달을 6주로 그린다 (REQ-WEB-38)
4. **목록**: 유형을 고르면 바로 바꾼다. 새 공시가 들어올 때의 움직임은 그대로 둔다 (REQ-WEB-36, REQ-WEB-30)
5. **하루 그래프**: 말풍선을 그래프 위로 올리고, 휴대폰 띠의 위쪽 여백을 28px에서 32px로 늘린다 (REQ-WEB-37)
6. **누름 색과 스크롤 막대 자리**: `DESIGN.md`의 Colors, Layout, Motion대로 (REQ-WEB-36, REQ-WEB-38, REQ-WEB-39)

범위 밖: 통계 화면(#116)

## 결정 필요
없음. 7가지 모두 시안에서 확정했다 (사용자, 2027-01-02)

## 검증

> 먼저 테스트 확인: 완료 (2027-01-02)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-WEB-39 | 단위 | 먼저 | `frontend/src/components/stat-section.test.tsx` | 가장 많은 건수만 막대가 가득 찬다, 기간과 시장 대비가 달라도 같은 건수는 같은 길이, 표본이 모자란 기간이 있어도 그린다, 0건은 막대 없음과 1건은 막대 있음 |
| REQ-WEB-38 | 단위 | 먼저 | `frontend/src/components/no-disclosure-day.test.tsx` | 4주, 5주, 6주인 달이 모두 6줄 |
| REQ-WEB-30, 36, 37, 38, 39 | 수동 | 나중 | 실제 화면을 1280, 390, 320px에서 측정 | 유형, 기간, 시장 대비, 달을 바꿔도 나머지 위치 그대로, 말풍선이 점을 가리지 않음, 누르는 순간의 색, 글자 200%에서 가로 넘침 없음 |

## Deviation Log
- `day-graph.tsx`: 휴대폰 말풍선 자리 4px을 `list-layout.tsx` 대신 그래프에 두었다 - 이유: 배치를 함께 쓰는 달력까지 4px 내려간다
- `stat-distribution.module.css`: 막대의 최소 너비 2px은 남겼다(시안은 0) - 이유: 0건은 막대 요소가 없어져 구분되고, 눈금이 넓어져 1건 막대가 1px보다 얇아질 수 있다
- `disclosure-row.tsx`, `disclosure-unavailable.tsx`: 목록의 줄은 누름 색을 0.15초에 걸쳐 바꾸는 지금 모습을 둔다 - 이유: 사용자 결정 2027-01-02. `DESIGN.md`를 여기에 맞췄다
- `fit-text.tsx`: 계획에 없던 글자 200% 넘침을 함께 고쳤다. 창 크기뿐 아니라 글자 크기가 바뀔 때도 다시 맞추고, 줄인 크기를 px 대신 rem으로 둔다 - 이유: 남은 문제도 한 번에 진행하자는 사용자 결정 2027-01-02

## 측정 결과 (2027-01-02, 목업 API, 1280, 390, 320px)
- 목록: 유형 7개를 골라도 제목, 로고, 그래프, 탭의 위치가 그대로다. 나타나는 움직임 0개
- 상세: 기간 4개와 시장 대비 2개 조합에서 막대 시작과 건수 자리가 그대로다. 나머지 글자의 이동은 1px 이하다(탭 글자가 굵어짐, 부호). 1280px에서 224건 315px, 109건 153px
- 달력: 24개월 모두 아래 내용과 페이지 높이가 그대로다
- 말풍선: 세 너비와 글자 200%(390, 320px)에서 점과 날짜를 가리지 않는다
- 글자 200%: 상세를 연 뒤에 글자를 키우면 "300억 원"이 줄지 않아 320px에서 가로로 11px 넘쳤다(고치기 전부터 있던 문제). 고친 뒤 1280, 390, 320px에서 150%, 200%로 키워도 넘침이 0px이고, 100%로 되돌리면 처음 크기로 돌아온다
