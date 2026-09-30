---
description: 커밋, 브랜치, 이슈, PR 작성 규칙
---

# Git Convention

## 커밋 메시지

형식: `{type}: 커밋 내용(#{이슈번호})`

| type | 용도 | 이슈 라벨 |
|---|---|---|
| feat | 새로운 기능 | 🌼 Feat |
| hotfix | 긴급 수정 | 🔥 HotFix |
| fix | 버그 수정 | 🔨 Fix |
| docs | 문서 변경 | 📚 Docs |
| test | 테스트 추가, 수정 | 🙆🏻‍♂️ Test |
| cicd | CI/CD 설정 변경 | 🚦CICD |
| refactor | 리팩토링 | 🧹Refactor |
| chore | 빌드, 설정 등 기타 | ⚡️Chore |
| analysis | 조사, 분석, 게이트 판정 | 🧪 Analysis |

`type`은 커밋 접두사, 브랜치 접두사, 이슈 라벨에 공통으로 쓴다. 라벨은 레포에 미리 만들어 둔다 (`harness/README.md`).

예시: `feat: 유상증자 방식별 세부 유형 파서 구현(#12)`

## 제목 규칙

이슈, PR, 커밋 제목에 공통으로 적용한다.

- 40자 이내, 명사형으로 끊어 쓴다
- 대상을 나열하지 말고 무엇을 해결했는지를 남긴다
- 클래스명 나열과 괄호 중첩을 쓰지 않는다
- 한국 개발자가 읽어 바로 이해되는 어휘를 쓴다

| 지양 | 지향 |
|---|---|
| `feat: RightsIssueParser, CbIssueParser 추가 (DS005 연동)` | `feat: 주요사항보고서 기반 세부 유형 파서 구현` |
| `fix: 배치 launcher(eventReturn→typeStat) 순서 오류` | `fix: 통계 배치가 앞 잡 실패에도 실행되는 문제 수정` |

## 표기 규칙

- 가운데점(`·`) 대신 콤마(`,`)
- 긴 대시(`—`) 대신 짧은 대시(`-`)
- 적용 범위: 이슈와 PR의 제목, 본문, 커밋 메시지

## 요구사항 연결

- 이슈 본문의 Related Requirements에 REQ ID를 적는다
- 계획서, 테스트 태그, PR 본문이 같은 REQ ID를 쓴다

## 팀 로스터

`Jungseokhwan`

1인 프로젝트라 PR 리뷰어를 지정하지 않는다. 합류자가 생기면 여기에 추가하고, `open-pr`이 호출자를 뺀 나머지를 리뷰어로 지정한다.

## 브랜치 전략

- `main` ← `develop` ← 개발 브랜치
- main과 develop에 직접 커밋하지 않는다
- 개발 브랜치: `{type}/{이슈번호}-{slug}` (slug는 영문 kebab-case)
- `develop` → `main` 머지가 배포다
