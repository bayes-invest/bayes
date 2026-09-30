# 계획서

`write-plan`이 만드는 구현 계획서를 보관한다.

- 파일명: `PLAN-{이슈번호}.md`, 템플릿: `.claude/skills/write-plan/template/PLAN-template.md`
- "무엇을, 왜"는 GitHub 이슈, "어떻게"는 계획서가 담당한다. 둘을 중복해 쓰지 않는다
- 검증 표의 "먼저" 행 테스트는 사용자가 확인한 뒤 `harness/scripts/lock-tests.sh`로 잠근다. `PLAN-{번호}.lock`에 경로와 해시가 남는다
- 보호(`pre-file.sh`, `pre-bash.sh`)와 사후 검사(`check-test-lock.sh`)는 계획서 표가 아니라 잠금 파일을 본다. 잠금 파일은 커밋한다
- 상단 `진행:` 줄은 스킬이 끝날 때마다 갱신한다. 세션 시작 훅이 이 줄로 이어갈 지점을 알려준다
- 구현 중 계획을 벗어난 지점은 `implement`가 Deviation Log에 기록한다
