---
name: Bayes
description: 공시의 사실과 과거 통계를 쉽고 친근하게 전하는 읽기 화면
colors:
  brand: "#6D1A2C"
  brand-strong: "#581222"
  on-brand: "#FFFFFF"
  page: "#FFFFFF"
  panel: "#F7EFF0"
  panel-pressed: "#EFE1E4"
  panel-strong: "#EBDCDF"
  panel-strong-pressed: "#E3D0D4"
  ink: "#241719"
  ink-secondary: "#66565A"
  line: "#DCC9CD"
  dot-muted: "#CDB4BA"
typography:
  key:
    fontFamily: "Wanted Sans Variable, Wanted Sans, Apple SD Gothic Neo, Malgun Gothic, sans-serif"
    fontSize: "3rem"
    fontWeight: 800
    lineHeight: 1.15
    letterSpacing: "-0.04em"
  name:
    fontSize: "2.375rem"
    fontWeight: 800
    lineHeight: 1.15
    letterSpacing: "-0.035em"
  stat:
    fontSize: "1.875rem"
    fontWeight: 800
    lineHeight: 1.25
    letterSpacing: "-0.03em"
  title:
    fontSize: "1.375rem"
    fontWeight: 800
    lineHeight: 1.35
    letterSpacing: "-0.02em"
  lead:
    fontSize: "1.125rem"
    fontWeight: 500
    lineHeight: 1.65
    letterSpacing: "-0.012em"
  body:
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.6
  label:
    fontSize: "0.9375rem"
    fontWeight: 500
    lineHeight: 1.5
  button:
    fontSize: "1rem"
    fontWeight: 800
    lineHeight: 1.6
  note:
    fontSize: "0.875rem"
    fontWeight: 400
    lineHeight: 1.6
rounded:
  sm: "14px"
  md: "18px"
  lg: "28px"
spacing:
  "1": "4px"
  "2": "8px"
  "4": "16px"
  "6": "24px"
  "8": "32px"
  "10": "40px"
  "12": "48px"
  "16": "64px"
components:
  button:
    backgroundColor: "{colors.brand}"
    textColor: "{colors.on-brand}"
    typography: "{typography.button}"
    rounded: "{rounded.md}"
    height: "56px"
  button-pressed:
    backgroundColor: "{colors.brand-strong}"
    textColor: "{colors.on-brand}"
  key-text:
    backgroundColor: "{colors.page}"
    textColor: "{colors.brand}"
    typography: "{typography.key}"
  page-note:
    backgroundColor: "{colors.page}"
    textColor: "{colors.ink-secondary}"
  panel:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.lg}"
    padding: "48px 24px"
  panel-note:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink-secondary}"
    typography: "{typography.note}"
  help-chip:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.brand}"
    rounded: "{rounded.sm}"
    height: "44px"
  help-chip-pressed:
    backgroundColor: "{colors.panel-pressed}"
    textColor: "{colors.brand}"
  help-chip-on-panel:
    backgroundColor: "{colors.panel-strong}"
    textColor: "{colors.brand}"
    rounded: "{rounded.sm}"
    height: "44px"
  help-chip-on-panel-pressed:
    backgroundColor: "{colors.panel-strong-pressed}"
    textColor: "{colors.brand}"
---

# Design System: Bayes

모든 화면이 따르는 기준이다. **색, 글자, 간격 값은 이 문서에서만 정한다.** 코드(`frontend/src/app/globals.css`)와 Figma는 이 값을 옮긴 것이고, 다르면 이 문서가 맞다.
화면의 배치는 `docs/design/mockups/`의 확정 시안을 따른다. 기준이 맞지 않으면 화면에서 예외를 두지 말고 이 문서를 먼저 고친다. 제품 맥락은 `PRODUCT.md`, 다른 공식 디자인 시스템에서 추린 참고 기준은 `docs/design/design-systems.md`에 있다.

## Overview

공시가 낯선 사람이 휴대폰에서 바로 이해하는 화면이다. 핵심 하나를 크게 보이고, 나머지는 쉬운 말과 넉넉한 간격으로 받친다.

- **무슨 공시인지, 얼마인지가 먼저 읽힌다.** 공시의 사실이 통계보다 크다
- 어려운 말은 그 자리에서 풀어 준다. 설명은 접어 두어 아는 사람을 방해하지 않는다
- 밝은 화면만 있다

## Colors

| 이름 | 쓰는 곳 |
|---|---|
| `brand` | 로고, 공시 유형, 가장 중요한 금액, 버튼, 도움말 글자, 분포와 하루 그래프의 점, 목록의 최근 시각과 고른 탭의 밑줄 |
| `brand-strong` | 버튼을 누를 때 |
| `on-brand` | 버튼 글자 |
| `page` | 기본 바탕, 옅은 판 위의 설명 상자 |
| `panel` | 통계 구역과 바닥글의 바탕, 흰 바탕 위의 도움말 버튼과 설명 상자 |
| `panel-strong` | 옅은 판 위의 도움말 버튼, 목록 화면의 바탕 |
| `panel-pressed`, `panel-strong-pressed` | 위 두 도움말 버튼을 가리키거나 누를 때. 목록에서는 누른 줄과 시간 축의 선, 하루 그래프에서 가리킨 칸 |
| `ink`, `ink-secondary` | 본문과 숫자, 항목 이름과 보조 정보 |
| `line` | 구분선, 차트 바닥선과 눈금선, 시간 축의 지난 점 |
| `dot-muted` | 하루 그래프에서 고르지 않은 유형의 점 |

- **`brand`를 넓은 바탕에 쓰지 않는다.** 짙은 바탕의 흰 글씨는 길게 읽으면 눈이 피로하다
- 한 구역에서 `brand`로 강조하는 글자는 두 곳까지다. 도움말 버튼은 세지 않는다. 여러 곳에 쓰면 핵심이 묻힌다. 목록은 예외로 줄마다 유형 이름을 `brand`로 쓴다. 무슨 공시인지가 훑을 때의 핵심이다
- **통계 숫자는 `ink`로 쓴다.** 방향은 색이 아니라 숫자의 부호와 차트의 0 기준선으로 보인다
- 노란 기가 도는 크림색 바탕을 쓰지 않는다
- 공시 유형을 색으로 구분하지 않는다. 여섯 가지 색은 색각 이상이 있으면 서로 구분되지 않는다. 유형은 글자로 보인다
- 평균과 중앙값 곡선의 두 색, 오류와 주의 색은 정하지 않았다. 필요한 화면의 시안에서 정한다

## Typography

글꼴은 Wanted Sans 하나다. 굵기는 400, 500, 700, 800만 쓴다.

| 역할 | 클래스 | 휴대폰 | 360px 미만 | PC(960px부터) | 쓰는 곳 |
|---|---|---|---|---|---|
| key | `text-key` | 48px | 42px | 64px | 화면에서 가장 중요한 숫자 하나 |
| name | `text-name` | 38px | 34px | 48px | 회사명, 페이지 제목 |
| stat | `text-stat` | 30px | 26px | 40px | 평균, 중앙값 |
| title | `text-title` | 22px | 22px | 26px | 구역 제목, 공시 유형, 나머지 핵심 숫자 |
| lead | `text-lead` | 18px | 18px | 20px | 요약 문장 |
| body | `text-body` | 16px | 16px | 16px | 설명, 버튼 |
| label | `text-label` | 15px | 15px | 16px | 항목 이름, 날짜, 메뉴, 표, 통계 고지 |
| note | `text-note` | 14px | 14px | 14px | 출처, 바닥글 면책, 차트 설명 |

- key, name, stat, title, 버튼, 통계 고지, 차트의 건수와 양쪽 이름은 800, 도움말 버튼과 "표로 보기"는 700, lead와 항목 이름은 500, 날짜, 시장, 메뉴, 표본 설명은 400으로 쓴다. 버튼은 `text-body font-heavy`다
- **14px보다 작은 글자는 쓰지 않는다.** 면책과 고지가 작으면 숨긴 것처럼 보인다
- 표와 바뀌는 숫자는 고정폭(`tabular-nums`), 크게 쓰는 숫자는 글자폭대로(`proportional-nums`) 써서 왼쪽 끝을 본문과 맞춘다
- 회사명은 한 줄이다. 길면 22px까지 줄이고, 그래도 넘치면 말줄임한다
- 금액과 통계 숫자는 자르지 않는다. 칸보다 길면 18px까지 줄이고, 그래도 넘치면 줄을 바꾼다
- 한글은 단어 중간에서 줄을 바꾸지 않는다

## Layout

휴대폰 세로 화면이 먼저다. 너비 320px에서도, 글자를 200%로 키워도 가로로 밀리거나 겹치지 않아야 한다.

| 관계 | 휴대폰 | PC |
|---|---|---|
| 항목 이름과 값(key는 글자가 커서 0) | 4px | 4px |
| 제목과 그 설명 | 8px | 8px |
| 같은 줄의 두 항목, 딸린 버튼 | 16px | 16px |
| 가까운 묶음(큰 금액과 나머지 숫자) | 24px | 24px |
| 다른 묶음(머리말, 요약, 핵심 숫자, 버튼) | 32px | 40px |
| 구역(공시 내용과 통계) | 48px | 64px |

- 좌우 여백은 24px, 360px보다 좁으면 20px이다. 600px부터는 너비 520px 한 단을 가운데에 둔다
- 두 칸으로 나눈 항목은 구역이 달라도 같은 세로줄에서 시작한다. 값이 길거나 글자를 키워 칸을 넘으면 아래로 내린다
- PC는 60rem부터다(`pc:` 분기점, 기본 글자에서 960px). 글자 크기와 배치가 같은 너비에서 바뀐다. 왼쪽에 공시 내용, 오른쪽에 통계를 절반씩 둔다. 값이 길어도 절반을 지킨다. 바깥 여백은 56px, 가운데 경계에서 양쪽 72px이고, 여백을 포함한 최대 너비는 1200px이다
- 목록 화면은 PC에서도 한 단이다. 바깥 여백과 최대 너비는 위와 같고, 제목과 하루 그래프만 나란히 둔다
- 누르는 영역은 높이 44px 이상이다. 문장 속 링크만 예외다

## Elevation & Depth

그림자를 쓰지 않는다. 구역은 바탕색과 간격으로 나눈다. 목록은 `panel-strong` 바탕 위에 위쪽이 둥근 흰 판을 올려 경계를 만든다.

## Shapes

도움말 버튼 14px, 버튼과 설명 상자 18px, 통계 구역 위쪽 28px(PC는 왼쪽 위 36px), 목록의 흰 판 위쪽 28px(PC는 네 모서리 36px).

## Motion

움직임은 누른 결과나 바뀐 내용을 알려줄 때만 쓴다.

- 0.15~0.3초로 짧게, 끝에서 부드럽게 멈춘다. 튕기지 않는다
- 버튼은 색이 바뀌고, 도움말과 표는 그 자리에서 열린다
- 목록에 새 공시가 들어오면 0.24초에 자리가 열리고 `panel` 바탕이 1.6초에 걸쳐 사라진다. 아래를 읽는 중이면 움직임 없이 넣고 읽던 줄을 제자리에 둔다
- **숫자와 차트는 움직이지 않는다.** 숫자가 올라가는 동안 사실과 다른 값이 보이고, 점이 솟으면 방향 신호로 읽힌다
- 넘치는 글자를 옆으로 흘리지 않는다. 스크롤에 맞춰 나타나는 효과를 쓰지 않는다
- 기기에서 "동작 줄이기"를 켰으면 이동과 크기 변화를 뺀다. 움직임이 없어도 내용은 모두 보여야 한다

## Components

- **로고**: 상자 없이 와인색 글자만 쓴다(`docs/design/bayes-wordmark.svg`). 높이 24px, PC 28px. 앱 아이콘(와인색 상자)은 텔레그램 프로필과 앱 아이콘에만, 브라우저 탭은 "B" 한 글자(`frontend/src/app/icon.svg`)를 쓴다
- **상단**: 흰 바탕(목록 화면은 `panel-strong`). 왼쪽 로고, 오른쪽 메뉴. 현재 메뉴는 굵은 `ink`. 갈 수 있는 화면이 하나뿐이면 메뉴를 두지 않는다
- **머리말**: 회사명과 시장 → 유형과 정정 여부 → 시각. 배지를 쓰지 않는다
- **핵심 숫자**: 가장 중요한 값 하나는 key로, 나머지는 title로 두 칸에 둔다
- **버튼**: 와인색 바탕, 높이 56px. 화면에 하나만 둔다
- **도움말**: 누르면 그 자리에서 설명이 열린다. 높이 44px. "표로 보기"는 바탕 없이 `ink` 글자로 둔다
- **문장 속 링크**: 둘레 글자와 같은 색에 밑줄을 긋는다. 가리키면 `brand`로 바뀐다
- **통계 구역**: 제목 → 표본 수와 기간 → 기준 → 평균, 중앙값, 양(+)인 비율 → 숫자 읽는 법 → 분포 → 표 → 통계 고지 → 주가 데이터 출처(REQ-DATA-15). 평균과 중앙값은 같은 크기로 나란히, 비율은 label 크기로 둔다
- **분포**: 점 하나가 공시 1건이다. 0에 세로 기준선(2px `ink`)을 두고, 기준선과 점 기둥 사이를 기둥끼리의 간격과 비슷하게 띄운다. 기준선은 글자를 키워도 두 가운데 기둥 사이에 있어야 한다. 기둥 위에 건수를 기둥 너비 안에서 쓰고 숫자 축 눈금은 두지 않는다. 같은 값을 접힌 표로 준다. 표본이 많아 점을 다 그릴 수 없을 때의 단위는 정하지 않았다
- **통계를 보일 수 없을 때**(REQ-STAT-21, REQ-DIS-15): 배치와 문구를 정하지 않았다. 상세 화면을 만들 때 시안으로 정한다
- **바닥글**: `panel` 바탕(목록 화면의 PC는 화면 바탕 그대로)에 API가 준 SHORT 면책과 "면책 안내" 링크(`/disclaimer`, REQ-DIS-06)를 둔다
- **하루 그래프**: 오늘 공시를 수집 시각에 따라 30분 칸에 점으로 쌓는다. 점 하나가 공시 1건이고 모두 `brand` 한 색이다. 09, 12, 15, 18시에 눈금을 두고 건수 축은 두지 않는다. 칸을 가리키거나 누르면 시간대와 건수를 보인다. 많은 날에는 점을 줄여 같은 높이에 담는다
- **유형 탭**: 흰 판 맨 위에 "전체"와 유형별 건수를 둔다. 고른 탭은 굵은 `ink`와 3px `brand` 밑줄이고, 스크롤하면 화면 위에 붙는다. 유형을 고르면 목록은 그 유형만, 그래프는 그 유형의 점만 진하게 보인다. 아이콘을 두지 않는다
- **시간 축 목록**: 왼쪽부터 시각, 점과 세로선, 공시다. 같은 시각의 공시는 한 묶음이고 시각은 한 번만 쓴다. 가장 최근 묶음의 시각과 점만 `brand`로 채운다. 묶음 사이의 구분선은 회사명 자리에서 시작한다
- **목록 항목**: 회사명(800, 18px, PC 20px)은 한 줄이고 넘치면 말줄임한다. 그 아래 유형(700, `brand`)과 시장, 정정은 유형 앞에 `[정정]` 글자로 붙인다. PC는 회사명, 유형, 시장을 한 줄에 맞춘다. 줄 전체를 누를 수 있고, 화면 낭독기는 회사명부터 읽는다. 오른쪽 화살표는 너비 360px 미만에서 숨긴다
- **공시가 없는 날**: 달력 → 흰 판에 이유(휴일 이름이나 요일은 `brand`), 다음 접수일, 다가오는 휴장일 5개. 달력은 오늘을 `brand`, 휴장일을 `dot-muted` 원으로 보인다. 달력 위 왼쪽에 연도와 월, 오른쪽에 이전 달과 다음 달 버튼(44px)을 두고, 다른 달에서는 그 앞에 이번 달로 돌아가는 "오늘" 버튼이 나온다. 이번 달에서도 그 자리를 비워 두고, 글자를 키우면 버튼 셋이 함께 아래 줄로 내려가 화살표 자리가 바뀌지 않는다. 올해 1월부터 다음 해 12월까지 넘기고, 끝에서는 버튼이 `dot-muted`로 흐려진다. 달력 아래에는 그 달 휴장일의 날짜와 이름을 쓴다. 달을 넘겨도 이유와 다가오는 휴장일은 오늘 기준 그대로다. 연말 휴장일은 시장만 쉬므로 공시가 없는 이유로 쓰지 않는다. 휴장일을 점 그래프로 그리지 않는다. 하루 그래프와 똑같아 보여 공시 건수로 읽힌다. 글자를 키워 좁아지면 휴일 이름을 날짜 아래로 내리고 달력 숫자는 칸에 맞춘다
- 초점 표시는 2px 와인색 테두리이고 2px 띄운다

### 말투

쉬운 해요체로 쓴다. 사실만 전하고 전망, 권유, 행동 촉구는 하지 않는다. 제목은 질문으로 써도 되지만 답을 암시하지 않는다("올랐을까요?"처럼 방향을 넣지 않는다). 면책과 고지 문장은 API가 준 그대로 쓴다.

### 확정한 화면 문구

사용자가 확정한 문구다(2026-12-23, 목록은 2026-12-24). 여기와 추적표에 없는 문구는 새로 짓지 말고 묻는다.

| 자리 | 문구 |
|---|---|
| 메뉴(통계 화면이 생길 때부터) | 오늘의 공시, 통계 |
| 목록 제목, 브라우저 탭 | 주요 공시, "주요 공시 - Bayes" |
| 목록 정정 표시, 시장 | [정정], 코스피, 코스닥 |
| 목록에 공시가 없을 때 | 오늘 올라온 주요 공시가 아직 없어요 (쉬는 날의 문구는 아래 줄) |
| 공시가 올라오지 않는 날 | {휴일 이름이나 요일} / 오늘은 공시가 올라오지 않는 날이에요 / 다음 접수일 / 다가오는 휴장일 / 연말 휴장: 주식시장만 쉬고 공시는 올라와요 / 달력: {연도}년 {월}월, 오늘, {일}일 {휴일 이름}, 휴장일이 없는 달이에요, 오늘이 연말 휴장일이면 이름 뒤에 (주식시장만 쉬고 공시는 올라와요). 화면 낭독기용 버튼 이름은 "이전 달", "다음 달" |
| 휴일 이름 | 새해 첫날, 성탄절, {휴일} 대체공휴일. 설날과 추석은 가운데 날만 명절 이름이고 앞뒤는 "연휴"를 붙인다. 하루에 둘이면 쉼표로 잇는다. 그 밖은 특일 정보의 이름 그대로 (PLAN-81 D1) |
| 목록을 불러오지 못했을 때 | 공시 목록을 불러오지 못했어요. 잠시 뒤 다시 확인해 주세요 |
| 목록 유형 탭 | 전체 {건수}, {유형} {건수} (화면 낭독기용 묶음 이름은 "공시 유형") |
| 하루 그래프 | 점 하나가 공시 1건이에요 / {시작} - {끝} {건수}건 |
| 상세 정정 표시 | 정정 공시 |
| 상세 유형 도움말 | {유형}가 뭐예요? (받침에 따라 "이"를 쓴다) |
| 상세 원문 버튼 | DART에서 원문 보기 |
| 통계 제목 | 과거 {유형} 공시, 그 뒤 5일은 어땠나요? |
| 통계 표본과 기준 | {기간} 공시 {건수}건을 모았어요 / 누적 초과수익률, 전체 시장 기준(ALL 통계로 대체했을 때만, REQ-STAT-24) |
| 지표 이름 | 평균, 중앙값, 양(+)인 비율 |
| 통계 도움말, 표 펼치기 | 숫자 읽는 법, 표로 보기 |
| 분포 설명 | 0보다 작음 (-), 0 이상 / 점 하나가 공시 1건이에요. 왼쪽일수록 낮은 구간이에요 |
| 바닥글 면책 페이지 링크 | 면책 안내 (REQ-DIS-06) |
| 주가 데이터 출처 | "주가 데이터: 금융위원회 주식시세정보, 지수시세정보 (공공데이터포털, 공공누리 제1유형)". "주식시세정보"는 https://www.data.go.kr/data/15094808/openapi.do, "지수시세정보"는 https://www.data.go.kr/data/15094807/openapi.do로 링크를 건다 (REQ-DATA-15, ADR-0010) |

도움말을 눌렀을 때 나오는 설명과 표 안의 문구("구간 (낮은 순)", "1 (가장 낮음)" 등)는 시안의 초안이다. 상세 화면을 만들 때 확정한다.

## Do's and Don'ts

### Do:

- **Do** 핵심 하나를 크고 굵게, 설명은 작고 가볍게 써서 차이를 분명히 한다
- **Do** 표본 수와 기간을 통계 제목 바로 아래에 둔다
- **Do** 숫자에는 +, - 부호를, 차트에는 0 기준선과 양쪽 이름을 둔다

### Don't:

- **Don't** 비율이나 평균 하나만 크게 띄워 방향 신호처럼 보이게 한다
- **Don't** 행동을 촉구하는 버튼, 배너, 강조 문구를 둔다
- **Don't** 같은 모양의 카드나 색 배지를 줄마다 되풀이한다
- **Don't** 그라데이션, 그림자, 장식용 아이콘, 이모지를 넣는다
