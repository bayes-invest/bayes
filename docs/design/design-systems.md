# 공식 디자인 시스템에서 가져온 기준

Apple, Google, Microsoft, IBM, Atlassian, Ant Design, KRDS(정부), 토스의 공식 문서를 2027-01-01에 읽고 Bayes에 맞는 것만 추렸다.
화면을 만들거나 검토할 때 이미 검증된 답이 있는지 먼저 확인하는 용도다.

- **값과 모양은 `DESIGN.md`가 정한다.** 이 문서와 다르면 `DESIGN.md`가 맞다. 여기 있는 수치는 비교 자료이지 토큰이 아니다
- 시안을 만들 때는 그 화면에 해당하는 절만 읽는다. `DESIGN.md`에 답이 없는 것을 정할 때 선택지의 근거로 쓴다
- 회사마다 답이 다르면 그 차이도 적었다. 한 회사의 규칙이라는 이유만으로 따르지 않는다
- 원문은 바꿔 써서 요약했다. 세부가 필요하면 괄호의 출처(맨 아래 목록)를 연다

## 1. 먼저 읽히게 하기

- 중요한 것을 위와 왼쪽에 둔다. 위에서 아래로 갈수록 자세해진다 [A-배치, M-대시보드]
- 강조하는 가장 쉬운 방법은 나머지를 약하게 하는 것이다 [N-대비]. 굵은 글자가 많으면 무엇이 중요한지 사라진다 [G-차트]
- 여백이 넓을수록 중요해 보인다. 선이나 상자보다 여백으로 먼저 나눈다 [I-간격, M-배치, K-목록]
- 같은 종류의 정보는 같은 크기, 같은 간격, 같은 시작선에 둔다 [G-간격, N-정렬]
- 사용자가 신중히 판단할 내용은 한쪽을 강조하지 않는다 [N-대비]. Bayes에서는 평균과 중앙값, 양쪽 분포가 여기에 해당한다
- 상세 화면은 되도록 펼쳐 둔다. 꼭 필요하지 않은 접기를 만들지 않는다 [N-상세]

## 2. 글자

| | 본문 | 가장 작은 글자 | 줄 높이 |
|---|---|---|---|
| Apple(iOS) | 17pt | 11pt | 글자 단계마다 다름 |
| Google | 16 | 12 | 본문 약 1.5배, 큰 글자 약 1.2배 |
| IBM | 콘텐츠 16px | 12px | 본문 1.5배 |
| Atlassian | 긴 글 16px | 12px(드물게) | 1.5배 |
| KRDS | 17px(최소 16px) | 13px | 모두 1.5배 이상 |
| 토스 | 17px | 11px | 약 1.5배 |
| **Bayes** | **16px** | **14px** | **본문 1.6배, 큰 글자 1.15~1.35배** |

- 본문 크기와 줄 높이는 공통 범위 안이고, 가장 작은 글자는 어느 시스템보다 크다. 줄이지 않는다
- 글자를 200%까지 키워도 읽을 수 있어야 한다. 나란한 항목은 세로로 내린다 [A-접근성, A-배치, M-접근성]
- 굵기는 네 가지 이하로 쓴다. KRDS는 아주 굵은 글자(extra bold)가 피로하다고 본다 [K-글자]. 800은 짧은 숫자와 제목에만 쓰고 문장에는 쓰지 않는다
- 표와 바뀌는 숫자는 고정폭으로 쓴다 [G-글자, N-글꼴]
- 한 줄 길이는 영어 기준 40~80자다 [G-목록, M-글자, T-글자]. 한글 기준은 어느 문서에도 없었다

## 3. 색과 대비

- 일반 글자는 바탕과 4.5:1, 큰 글자와 뜻을 가진 그림은 3:1 이상 [A-접근성, G-대비, M-접근성, I-접근성, T-색]
- 색 하나로 뜻을 전하지 않는다. 부호, 모양, 글자 중 하나를 함께 쓴다 [A-접근성, G-차트, M-색, I-상태, T-색, K-접근성]
- 강조색을 넓은 면에 깔지 않는다 [M-색]
- **그대로 가져오면 안 되는 것**: 양수는 초록, 음수는 빨강으로 쓰는 서구식 관례 [I-상태]와 빨강 상승, 초록 하락을 쓰는 중국식 관례 [N-차트 색]. 한국의 주가 색과 다르고, Bayes는 방향을 색으로 보이지 않는다

## 4. 목록과 표

- 목록 한 줄은 짧게, 이름의 위치를 줄마다 바꾸지 않는다. 보조 정보(시각, 시장)는 정해진 자리에 둔다 [G-목록, A-목록]
- 줄 전체를 누르게 한다 [M-목록, N-가벼움]
- 표의 숫자는 오른쪽, 글자와 날짜는 왼쪽으로 맞춘다. 소수점 자릿수를 통일한다 [K-표, N-정렬, M-표]
- 머리글은 짧은 명사로 쓰고 비워 두지 않는다 [A-목록, T-표, I-표]. 표 제목(caption)과 머리글 표시(th, scope)를 넣는다 [K-표]
- 세로 구분선은 쓰지 않고 열 수를 줄인다. 좁은 화면에서 단순한 표는 세로로 풀어 놓는다 [K-표]
- 값이 없는 칸은 비워 두지 않는다. 표기는 KRDS `-`, Ant Design은 문서마다 `-`와 `--`로 갈린다 [K-표, N-표기]. 없는 이유가 있으면 이유를 쓴다
- 줄 바탕색만으로 중요한 뜻을 전하지 않는다 [T-표]

## 5. 차트

- **차트 종류**: 범주 비교는 막대, 시간에 따른 변화는 선, 값이 퍼진 모양은 히스토그램이나 점 [G-차트, A-차트, N-차트]. 낯선 모양보다 흔한 모양이 낫고, 낯선 모양이면 읽는 법을 알려준다 [A-차트 쓰기]
- **0 기준선**: 막대와 면적은 반드시 0에서 시작한다. 선은 0이 아니어도 된다 [I-축, G-차트, A-차트]. Bayes의 선은 양과 음을 함께 보이므로 0을 항상 넣는다
- **없는 값**은 잇거나 채우지 않는다. 시간 축의 간격을 중간에 바꾸지 않는다 [I-축]. REQ-WEB-31의 "거래일에 비례"와 같다
- **이름표**: 선이나 점 옆에 바로 쓴다. 범례는 직접 쓸 수 없을 때만 쓰고, 휴대폰에서는 차트 위에 둔다 [G-차트, I-차트 구성]. 글자를 돌리거나 세로로 쌓지 않는다 [G-차트]
- **선이 둘 이상이면** 색과 함께 점 모양이나 선 무늬를 다르게 한다 [A-차트, M-차트 접근성, T-차트 색]
- **데이터가 가장 눈에 띄어야 한다.** 축, 눈금, 설명은 그보다 약하게 한다 [A-차트]
- **요약 한 줄을 함께 둔다.** 차트를 보기 전에 무엇을 보는지 알 수 있어야 한다 [A-차트]. Bayes에서는 방향을 해석하는 문장이 아니라 무엇을 몇 건 모았는지를 쓴다
- **누르지 않아도 핵심이 보여야 한다.** 가리키거나 눌러야 나오는 것은 보조 정보뿐이다 [A-차트, M-차트 접근성]
- **작은 화면**: 그리는 폭을 최대로 쓰고 단위는 제목으로 옮긴다 [A-차트]. 중요한 점을 화면 밖에 두지 않는다 [G-차트]. 점이 작으면 점이 아니라 차트 전체나 칸을 누르게 한다 [A-차트]
- **표를 함께 준다.** 화면 낭독기용 설명에는 차트 종류가 아니라 요점을 쓴다 [I-차트 구성, M-차트 접근성, T-차트 색]
- **같은 자료를 다른 화면에서 보이면** 모양, 색, 이름을 똑같이 쓴다 [A-차트 쓰기]. 상세 화면과 통계 화면이 여기에 해당한다

## 6. 비었을 때, 실패했을 때, 기다릴 때

- **빈 화면**은 왜 비었는지 먼저 말한다. 할 수 있는 일이 있으면 하나만 알려주고, 없으면 언제 생기는지 말한다 [I-빈 화면, T-빈 화면, N-빈 화면]
- 표나 차트가 비면 빈 틀을 남기지 않고 그 자리 전체를 설명으로 바꾼다 [I-빈 화면]
- 빈 화면은 곧 바뀌는 자리다. 거기에만 있는 중요한 정보를 두지 않는다 [A-문구]
- **실패 문구**는 무슨 일인지와 다음에 할 일을 1~2문장으로 쓴다. 오류 코드, 사용자 탓, "앗" 같은 감탄사를 쓰지 않는다. 원인을 모르면 지어내지 않는다 [A-문구, T-오류, N-문구, I-빈 화면]
- **기다릴 때**는 들어올 내용과 같은 크기의 빈 틀(스켈레톤)을 써서 화면이 밀리지 않게 한다 [T-스켈레톤, M-스켈레톤]. 짧은 기다림에는 아무것도 띄우지 않는다. 기준은 Google 0.2초, KRDS와 Microsoft 1초, IBM 3초로 다르다

## 7. 도움말과 접기

- **꼭 알아야 하는 것은 숨기지 않는다** [G-툴팁, M-정보 버튼, I-토글팁, T-툴팁, K-툴팁]. 숨겨도 되는지는 "이걸 안 눌러도 숫자를 잘못 읽지 않는가"로 판단한다
- 휴대폰에는 가리키기(hover)가 없다. 도움말은 눌러서 열고 다시 눌러 닫는다 [K-툴팁, I-토글팁, M-정보 버튼]
- 설명은 1~2문장(KRDS는 150자 안팎)으로 쓴다 [M-정보 버튼, K-툴팁]
- 한 구역에 도움말이 두세 개를 넘으면 도움말을 늘리지 말고 본문을 쉽게 고친다 [M-정보 버튼]
- 접기는 대부분의 사람이 다 읽는 내용에 쓰지 않는다 [I-접기, K-접기]. 머리글 전체를 누르게 하고, 열면 무엇이 나오는지 머리글에 쓴다 [I-접기, A-접기]
- 키보드로 여닫을 수 있고, 펼친 상태를 화면 낭독기에 알린다 [K-접기]

## 8. 누르기, 초점, 움직임

- 누르는 영역은 Apple과 Microsoft(웹), KRDS 44, Google 48이다. Bayes는 44px 이상이다. 가까이 붙은 버튼은 사이도 띄운다 [A-접근성]
- 초점 테두리는 바탕과 3:1 이상이고, 선택 표시와 구분한다 [I-접근성, T-색]
- 움직임은 바뀐 것을 알릴 때만 쓴다. 자주 하는 동작에는 넣지 않고, 끝날 때까지 기다리게 하지 않는다 [A-움직임, N-움직임]
- 길이는 작은 변화 50~200ms, 중간 250~400ms가 공통 범위다 [G-움직임, T-움직임, I-움직임]. `DESIGN.md`의 0.15~0.3초가 이 안에 있다
- 동작 줄이기를 켜면 움직임 없이 바로 바꾼다 [T-움직임, M-움직임]

## 9. 문구와 숫자

- 중요한 말을 앞에 두고, 쉬운 말과 능동형으로 짧게 쓴다 [A-문구, M-문구, N-문구, S-문구]. 같은 것은 늘 같은 이름으로 부른다 [A-문구, N-문구]
- 링크와 버튼은 누르면 무엇이 나오는지 쓴다. "여기"라고 쓰지 않는다 [A-문구, M-문구]
- 느낌표를 쓰지 않는다 [G-문구, M-문구, N-문구]
- 해요체, 되도록 능동형과 긍정형으로 쓴다 [S-문구]. 사실을 밝히는 부정문("보여드릴 수 없어요")은 그대로 쓴다
- 날짜를 숫자만으로 줄여 쓰면 헷갈린다. 상대 시각("3분 전")을 쓰면 실제 시각도 볼 수 있게 한다 [T-날짜]
- 큰 수의 만, 억 표기는 한국어 문서에도 기준이 없었다. 추적표의 표시 규칙을 따른다

## Bayes와 다르거나 아직 정하지 않은 것

여기 적힌 것은 결정이 아니다. 해당 화면의 시안에서 선택지로 보이고 사용자가 정한다.

| 항목 | 공식 문서 | 지금 | 정할 곳 |
|---|---|---|---|
| 표본이 많을 때 분포 | 히스토그램, 0에서 시작하는 막대 | 점 하나가 1건. 많을 때의 단위 미정 | 상세 화면 시안 |
| 통계를 보일 수 없을 때 | 차트 틀을 남기지 않고 이유로 바꾼다 | 배치와 문구 미정 | 상세 화면 시안 |
| "누적 초과수익률"의 뜻 | 숫자를 잘못 읽을 수 있으면 숨기지 않는다 | "숫자 읽는 법"을 눌러야 나온다 | 상세 화면 시안 |
| 표의 빈 값 | `-` 또는 이유 | 정하지 않음 | 상세 화면 시안 |
| 평균과 중앙값 곡선 | 색과 함께 점 모양이나 선 무늬, 선 옆 이름표 | 두 색 미정 | 통계 화면 시안 |
| 흐린 점(`dot-muted`) | 뜻을 가진 그림은 3:1 이상 | 흰 바탕에서 1.94:1. 하루 그래프에서 고르지 않은 유형의 점에 쓰고, 건수는 글자로도 있다. 달력 휴장일 원의 옅은 색은 사용자가 그대로 두기로 정했다(2026-12-24) | 목록 화면을 다시 손볼 때 |

## 읽은 범위와 한계

- Material Design의 데이터 시각화 문서는 더 이상 갱신하지 않는 이전 판(M2)이다. 지금 판(M3)에는 같은 문서를 찾지 못했다
- IBM의 축 문서는 작성 중이라고 표시돼 있다. Atlassian의 움직임 문서는 미리 보기 판이다
- KRDS의 글자 크기는 17px가 기본이지만 Pretendard GOV가 작아 보여서 정한 값이다. Wanted Sans에 그대로 옮기지 않는다
- 토스 문서는 토스 앱 안에서 도는 서비스용이다. 색의 역할, 대비, 누르는 영역, 숫자 표기 기준은 공개 문서에 없었다
- Ant Design은 PC 업무 화면이 기준이라 본문 14px 같은 수치는 가져오지 않는다

## 출처

- **A, Apple** Human Interface Guidelines (https://developer.apple.com/design/human-interface-guidelines/): 글자 `typography`, 배치 `layout`, 접근성 `accessibility`, 차트 `charts`, 차트 쓰기 `charting-data`, 목록 `lists-and-tables`, 접기 `disclosure-controls`, 움직임 `motion`, 문구 `writing`
- **G, Google** Material Design (https://m3.material.io/): 글자 `styles/typography/applying-type`, 간격 `foundations/layout/understanding-layout/spacing`, 대비 `foundations/designing/color-contrast`, 툴팁 `components/tooltips/guidelines`, 목록 `components/lists/guidelines`, 움직임 `styles/motion/easing-and-duration/tokens-specs`, 문구 `foundations/content-design/style-guide/grammar-and-punctuation`, 기다림 `components/loading-indicator/guidelines`. 차트 https://m2.material.io/design/communication/data-visualization.html
- **M, Microsoft** Fluent 2 (https://fluent2.microsoft.design/): 글자 `typography`, 색 `color`, 배치 `layout`, 접근성 `accessibility`, 움직임 `motion`, 문구 `content-design`, 목록과 정보 버튼과 스켈레톤 `components/web/react/core/{list, infolabel, skeleton}/usage`. Power BI (https://learn.microsoft.com/en-us/power-bi/): 대시보드 `create-reports/service-dashboards-design-tips`, 차트 접근성 `create-reports/desktop-accessibility-creating-reports`, 표 `visuals/power-bi-visualization-tables`
- **I, IBM** Carbon (https://carbondesignsystem.com/): 축 `data-visualization/axes-and-labels`, 차트 구성 `data-visualization/chart-anatomy`, 상태 `patterns/status-indicator-pattern`, 빈 화면 `patterns/empty-states-pattern`, 표 `components/data-table/usage`, 토글팁 `components/toggletip/usage`, 접기 `components/accordion/usage`. 간격, 움직임, 접근성은 Foundations의 Spacing, Motion, Accessibility
- **T, Atlassian** Design System (https://atlassian.design/): 글자 `foundations/typography/applying-typography`, 색 `foundations/color`, 차트 색 `foundations/color/data-visualization-color`, 움직임 `foundations/motion`, 표 `components/dynamic-table/usage`, 스켈레톤 `components/skeleton/usage`, 툴팁 `components/tooltip/usage`, 빈 화면 `components/empty-state/usage`, 오류 `foundations/content/designing-messages/error-messages`, 날짜 `foundations/content/date-time`
- **N, Ant Design** (https://github.com/ant-design/ant-design/tree/master/docs/spec): 대비 `contrast`, 정렬 `alignment`, 상세 `detail-page`, 글꼴 `font`, 표기 `data-format`, 가벼움 `lightweight`, 빈 화면 `research-empty`, 움직임 `motion`, 문구 `copywriting`. AntV (https://antv.antgroup.com/zh/specification/): 차트 `graph/chart`, 차트 색 `language/palette`
- **K, KRDS** (https://www.krds.go.kr/html/site/): 글자 `style/style_03.html`, 목록 `global/global_04.html`, 접근성 `utility/utility_04.html`, 표 `component/component_04_11.html`, 접기 `component/component_04_07.html`, 툴팁 `component/component_08_05.html`, 스피너 `component/component_07_02.html`
- **S, 토스** TDS (https://tossmini-docs.toss.im/tds-mobile): 글자 `foundation/typography/`. 문구 https://developers-apps-in-toss.toss.im/design/consumer-ux-guide.md
