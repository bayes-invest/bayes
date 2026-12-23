---
name: Bayes
description: 공시의 사실과 과거 통계를 차분하게 전하는 읽기 화면
colors:
  brand: "#6D1A2C"
  brand-subtle: "#EDE3E5"
  on-brand: "#FFFFFF"
  page: "#F8F7F7"
  card: "#FFFFFF"
  ink: "#1A1718"
  ink-secondary: "#585456"
  ink-muted: "#746F72"
  line: "#E1DEDF"
  line-strong: "#C9C5C7"
  up: "#D9363E"
  down: "#2563C4"
  flat: "#746F72"
typography:
  display:
    fontFamily: "Pretendard Variable, Pretendard, Malgun Gothic, Apple SD Gothic Neo, sans-serif"
    fontSize: "2rem"
    fontWeight: 700
    lineHeight: 1.25
  headline:
    fontSize: "1.5rem"
    fontWeight: 700
    lineHeight: 1.25
  title:
    fontSize: "1.25rem"
    fontWeight: 700
    lineHeight: 1.25
  lead:
    fontSize: "1.125rem"
    fontWeight: 400
    lineHeight: 1.7
  body:
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.5
  label:
    fontSize: "0.875rem"
    fontWeight: 400
    lineHeight: 1.5
rounded:
  sm: "6px"
  md: "10px"
  lg: "16px"
spacing:
  "1": "4px"
  "2": "8px"
  "3": "12px"
  "4": "16px"
  "6": "24px"
  "8": "32px"
  "12": "48px"
  "16": "64px"
components:
  card:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ink}"
    rounded: "{rounded.lg}"
    padding: "16px"
  badge:
    backgroundColor: "{colors.brand-subtle}"
    textColor: "{colors.brand}"
    rounded: "{rounded.sm}"
    padding: "0 8px"
  link-button:
    backgroundColor: "{colors.card}"
    textColor: "{colors.brand}"
    rounded: "{rounded.md}"
    height: "48px"
---

# Design System: Bayes

모든 화면이 따르는 기준이다. 개별 화면의 배치는 화면마다 시안을 만들어 정한다. 화면을 만들다 기준이 맞지 않으면 화면에서 예외를 두지 말고 이 문서를 먼저 고친다.
제품 맥락은 `PRODUCT.md`, 견본은 `docs/design/sample.html`, 코드 값은 `frontend/src/app/globals.css`에 있다. 값을 바꾸면 이 문서와 코드를 함께 고친다.

## Overview

공시가 낯선 사람이 휴대폰에서 한 번 훑고 이해하는 화면이다. 와인색은 맨 위에 모아 Bayes의 화면임을 알린다. 나머지는 조용하게 두어 숫자와 분포가 먼저 보이게 한다.

- 화면마다 주인공은 하나다. 공시 상세의 주인공은 과거 통계와 분포를 묶은 카드다
- **훑는 화면과 읽는 화면을 나눈다.** 목록은 흰 바탕에 구분선만 둔 줄로, 상세와 통계는 옅은 회색 바탕에 흰 카드로 만든다. 카드는 서로 다른 내용을 묶을 때만 쓰고, 같은 모양의 항목을 되풀이하는 데 쓰지 않는다
- 밝은 화면만 있다. Figma의 어두운 화면 값은 일부뿐이라 필요할 때 따로 정한다

## Colors

Figma `Bayes Design Tokens`에서 가져왔다.

| 이름 | Figma | 쓰는 곳 |
|---|---|---|
| `brand` | brand/primary, text/link | 상단 띠, 링크 |
| `brand-subtle` | brand/100 | 상세의 배지 바탕, 상단 띠 위의 보조 글자 |
| `on-brand` | brand/on-primary | 상단 띠 위의 글자 |
| `page`, `card` | surface/page, surface/card | 카드 화면의 바탕과 목록 줄을 누를 때의 바탕, 카드와 목록 화면의 바탕 |
| `ink`, `ink-secondary`, `ink-muted` | text/primary, secondary, muted | 본문, 보조 정보, 아이콘 |
| `line`, `line-strong` | border/default, strong | 카드 테두리와 구분선, 버튼 테두리와 차트 바닥선 |
| `up`, `down`, `flat` | market/up, down, flat | 통계 숫자와 분포 막대의 +, -, 0 |

- **빨강과 파랑은 통계에만 쓴다.** 상태 표시, 강조, 버튼에 쓰지 않는다
- **빨간 숫자는 흰 카드 위에만 둔다.** 흰 바탕 대비는 4.62:1이지만 `page` 바탕에서는 4.32:1로 기준에 못 미친다
- 오류, 주의 색은 정하지 않았다. 필요한 화면이 생기면 `up`과 헷갈리지 않게 정한다

## Typography

글꼴은 Pretendard 하나다. 굵기는 400, 500, 700만 쓴다.

| 역할 | 클래스 | 크기 | 쓰는 곳 |
|---|---|---|---|
| display | `text-3xl font-bold` | 32px 굵게 | PC 화면의 큰 제목 |
| headline | `text-2xl font-bold` | 24px 굵게 | 회사명, 페이지 제목, 통계 숫자 |
| title | `text-xl font-bold` | 20px 굵게 | 화면의 주인공 카드 제목 |
| lead | `text-lg` | 18px | 요약 본문. 굵게 쓰면 상세의 공시 유형 |
| body | `text-base` | 16px | 일반 본문, 핵심 숫자. 굵게 쓰면 보통 카드 제목, 목록의 회사명 |
| label | `text-sm` | 14px | 날짜, 시각, 시장, 표본, 면책과 고지. 중간 굵기로 쓰면 목록의 공시 유형 |

- **14px보다 작은 글자는 쓰지 않는다.** 면책과 고지도 14px이다. Figma의 12px은 휴대폰에서 작아 숨긴 것처럼 보일 수 있어 뺐다
- 숫자는 고정폭(`tabular-nums`)으로 쓴다
- 한글은 단어 중간에서 줄을 바꾸지 않는다

## Layout

- 휴대폰 세로 화면이 먼저다. 좌우 여백 16px, 너비 320px에서도 가로로 밀리지 않아야 한다
- 간격은 4px 단위다. 같은 이야기의 카드 사이는 12px, 이야기가 바뀌면(공시 내용 → 과거 통계) 32px
- 목록 줄은 위아래 12px 여백과 1px `line` 구분선으로 나눈다
- 글자와 함께 커져야 하는 칸 너비는 rem이나 `max-content`로 둔다. 글자를 200%로 키워도 겹치지 않아야 한다
- PC 화면의 배치는 화면별 시안에서 정한다

## Elevation & Depth

그림자를 쓰지 않는다. 카드는 바탕색 차이와 1px `line` 테두리로 구분한다.

## Shapes

카드 16px, 버튼 10px, 배지 6px. 차트 막대는 위쪽만 6px이다.

## Components

- **로고**: 화면 안에서는 상자 없이 글자만 쓴다(`docs/design/bayes-wordmark.svg`). 높이 20px, 와인색 띠 위에서는 흰색. 회사명보다 크게 쓰지 않는다. 앱 아이콘(와인색 상자)은 텔레그램 프로필과 앱 아이콘에만, 브라우저 탭은 "B" 한 글자(`frontend/src/app/icon.svg`)를 쓴다
- **상단 띠**: 와인색. 왼쪽 로고, 오른쪽 메뉴. 현재 메뉴는 굵은 흰 글자와 밑줄. 갈 수 있는 화면이 하나뿐이면 메뉴를 두지 않는다(통계 화면이 생길 때 넣는다). 공시 상세에서는 회사명, 유형, 시장과 시각까지 한 띠로 잇는다
- **카드**: 흰 바탕, 테두리 1px. 카드 안에 카드를 넣지 않는다
- **배지**: 공시 상세의 정정 표시. 목록에서는 배지 대신 유형 앞에 `[정정]`을 글자로 붙인다. 목록의 절반쯤이 정정이라 배지를 쓰면 화면이 배지로 찬다
- **통계 카드**: 제목 → 표본 수와 기간 → 기준 → 평균, 중앙값, 양(+)인 비율 → 분포 → 표 → 통계 고지 → 주가 데이터 출처(14px `ink-secondary`, REQ-DATA-15) 순서. 평균과 중앙값은 같은 크기로 나란히 둔다. 비율은 색 없이 `ink`로 쓴다
- **분포 막대**: 0에 세로 기준선(2px `ink`), 왼쪽 `down`, 오른쪽 `up`. 바닥에 -, 0, +만 쓰고 숫자 눈금은 두지 않는다. 막대 사이 2px. 값은 접힌 표로 준다
- **목록 항목**: 왼쪽 시각(`ink-secondary`), 오른쪽 첫 줄에 회사명, 둘째 줄에 유형(`ink`, 중간 굵기)과 시장(`ink-secondary`). 640px부터는 시각, 회사명, 유형, 시장을 한 줄에 맞춘다. 최대 너비 640px로 가운데에 둔다
  - 회사명은 한 줄이다. 넘치면 말줄임하고 전체 이름은 상세에서 보인다
  - 줄 전체를 누를 수 있다. 가리키거나 누르면 바탕이 `page`로 바뀐다. 꺾쇠, 카드, 배지를 두지 않는다
  - 화면 낭독기는 회사명부터 읽게 회사명을 시각보다 먼저 쓴다
- **링크 버튼**: 흰 바탕, `line-strong` 테두리, 와인색 굵은 글자
- 초점 표시는 2px 와인색 테두리다. 와인색 띠 위에서는 흰색으로 바꾼다

### 확정한 화면 문구

사용자가 확정한 문구다(2026-12-23). 여기와 추적표에 없는 문구는 새로 짓지 말고 묻는다.

| 자리 | 문구 |
|---|---|
| 메뉴(통계 화면이 생길 때부터) | 오늘의 공시, 통계 |
| 목록 제목, 브라우저 탭 | 주요 공시, "주요 공시 - Bayes" |
| 목록 정정 표시, 시장 | [정정], 코스피, 코스닥 |
| 목록에 공시가 없을 때 | 오늘 올라온 주요 공시가 아직 없습니다 |
| 목록을 불러오지 못했을 때 | 공시 목록을 불러오지 못했습니다. 잠시 뒤 다시 확인해 주세요 |
| 상세 카드 제목 | 요약, 핵심 숫자, 과거 같은 유형 공시 이후 5일, 분포 |
| 지표 이름 | 누적 초과수익률 |
| 차트 표 펼치기 | 표로 보기 |
| 주가 데이터 출처 | "주가 데이터: 금융위원회 주식시세정보, 지수시세정보 (공공데이터포털, 공공누리 제1유형)". "주식시세정보"는 https://www.data.go.kr/data/15094808/openapi.do, "지수시세정보"는 https://www.data.go.kr/data/15094807/openapi.do로 링크를 건다 (REQ-DATA-15, ADR-0010) |
| 원문 링크 | DART 원문 |

## Do's and Don'ts

### Do:

- **Do** 표본 수와 기간을 통계 제목 바로 아래에 둔다
- **Do** +, - 부호를 색과 함께 항상 표시한다
- **Do** 화면마다 가장 중요한 카드 하나만 크게 한다

### Don't:

- **Don't** 비율이나 평균 하나만 크게 띄워 방향 신호처럼 보이게 한다
- **Don't** 행동을 촉구하는 버튼, 배너, 강조 문구를 둔다
- **Don't** 와인색을 통계 숫자나 차트에 쓴다
- **Don't** 그라데이션, 그림자, 장식용 아이콘을 넣는다
- **Don't** 같은 모양의 둥근 카드나 색 배지를 줄마다 되풀이한다
