# [PLAN-14] 프로젝트 골격과 모듈 경계 규칙 구축

> 이슈: #14 / 브랜치: feat/14-multimodule-skeleton
> 요구사항: REQ-ARCH-03, REQ-ARCH-04, REQ-ARCH-05, REQ-ARCH-06, REQ-ARCH-07, REQ-ARCH-08, REQ-ARCH-09, REQ-ARCH-13, REQ-ARCH-15, REQ-ARCH-16, REQ-ARCH-18, REQ-ARCH-21, REQ-BASE-09, REQ-BASE-10, REQ-DIS-01, REQ-DIS-03, REQ-DIS-04

## 목표
코드가 없어 기능 이슈를 시작할 수 없다. 단일 Gradle 프로젝트(ADR-0007)로 골격, 공통 예외, 면책 상수, Clock을 세우고, 패키지 경계를 ArchUnit으로 막는다.

## 영향 범위
- 신규: `settings.gradle`, `build.gradle`(Groovy), `gradle/libs.versions.toml`, `gradle/eclipse-formatter.xml`, `gradlew`, `gradle/wrapper/*` (Gradle 9.8.2)
- 신규: `src/main/java/bayes/common/error/{ErrorCode,BayesException}.java`, `common/disclaimer/Disclaimer.java`
- 신규: `src/main/java/bayes/app/{server,sender,batch}/{Server,Sender,Batch}Application.java`, 각 `config/ClockConfig.java`
- 신규: `src/test/java/bayes/architecture/` 규칙, 적용 테스트, 위반 확인 테스트 / `src/test/java/bayes/{루트}/fixture/` 위반 fixture
- 신규: `docs/adr/0007-single-gradle-project.md`
- 수정: 금지어 목록 `common/src/main/resources/...` → `src/main/resources/compliance/forbidden-words.txt`, `check-compliance.sh` 경로
- 수정: `.claude/rules/*`의 `paths`, `requirements.md`(ARCH-12, 17 폐기, ARCH-21 신설, 테스트 경로), ADR 목록, `.gitignore`

## 구현 계획
1. **빌드** (REQ-ARCH-16, REQ-ARCH-21)
   - 버전은 카탈로그 한 곳: Spring Boot 4.1.2, ArchUnit 1.5.1, Spotless 8.11.0. 나머지 라이브러리는 쓰는 이슈에서 추가
   - `integrationTest` 소스셋과 태스크, `check`에 연결. Spotless(Eclipse 포맷터)
   - bootJar 하나, `PropertiesLauncher`로 진입 클래스 선택. 기본 `ServerApplication`
2. **common** (REQ-BASE-10, REQ-DIS-01, REQ-DIS-03, REQ-DIS-04)
   - `enum ErrorCode`: 명세 §6.1의 12개 상수. 필드는 `code`, `message`만
   - `BayesException(ErrorCode)`, `(ErrorCode, String detail)` → 메시지 `"{message}: {detail}"`, `(ErrorCode, Throwable cause)`, `getErrorCode()`
   - `final class Disclaimer`: `SHORT`, `STAT_NOTICE`. `LONG`은 OQ-14 해결 후
3. **app** (REQ-BASE-09, REQ-ARCH-21)
   - 진입 클래스 3개: `@SpringBootApplication(scanBasePackages = "bayes.app.{이름}")`
   - 각 `config/ClockConfig`: `Clock.system(ZoneId.of("Asia/Seoul"))` (명세 §5.4)
4. **architecture** (REQ-ARCH-03~09, 13, 15, 18)
   - `BayesArchitectureRules`: 규칙을 메서드로 노출. 의존 방향(계층), domain 순수성, 모듈 격리와 상호 비의존, client 상호 비의존, 어댑터 → 모듈 금지, common 고립, 루트 패키지 허용 목록, 인자 없는 시각 호출 금지, persistence ↔ messaging 금지
   - 모듈이 비어 있어 `allowEmptyShould(true)` 유지 (REQ-ARCH-14는 범위 밖)
   - `ArchitectureTest`: 실제 클래스(테스트 제외)에 전부 적용

## 결정 필요
- [x] `Disclaimer.LONG` - 이번엔 만들지 않음 (OQ-14 열린 채로)
- [x] 빌드 구조 - 단일 Gradle 프로젝트, Groovy (ADR-0007)

## 검증

> 먼저 테스트 확인: 완료 (11-05)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-BASE-10 | 단위 | 먼저 | `src/test/java/bayes/common/error/ErrorCodeTest.java` | §6.1 12개 코드와 메시지, 형식 `^[A-Z]{3}-\d{3}$`, 중복 없음, 필드는 code, message뿐 |
| REQ-BASE-10 | 단위 | 먼저 | `src/test/java/bayes/common/error/BayesExceptionTest.java` | 세 생성자: errorCode, 메시지(기본, detail), cause 보존 |
| REQ-DIS-01, 03, 04 | 단위 | 먼저 | `src/test/java/bayes/common/disclaimer/DisclaimerTest.java` | SHORT, STAT_NOTICE 문구 일치, final, private 생성자 |
| REQ-BASE-09 | 단위 | 먼저 | `src/test/java/bayes/app/{server,sender,batch}/config/ClockConfigTest.java` | 존이 Asia/Seoul, UTC나 고정 오프셋 아님 |
| REQ-ARCH-13, 03~09, 15, 18 | 아키텍처 | 먼저 | `src/test/java/bayes/architecture/ArchitectureRuleViolationTest.java` + `src/test/java/bayes/*/fixture/*` | 규칙마다 위반 fixture → 실패, 준수 fixture → 통과 |
| REQ-ARCH-03~09, 15, 18 | 아키텍처 | 나중 | `src/test/java/bayes/architecture/ArchitectureTest.java` | 실제 코드에 규칙 적용 |
| REQ-BASE-09, REQ-ARCH-21 | 통합 | 나중 | `src/integrationTest/java/bayes/app/{server,sender,batch}/*ApplicationIntegrationTest.java` | 컨텍스트 기동, `Clock` 빈 하나, Asia/Seoul |

## Deviation Log
- 뼈대: `src/main/java/bayes/common/error/{ErrorCode,BayesException}.java`, `common/disclaimer/Disclaimer.java`, `app/*/config/ClockConfig.java`, `src/test/java/bayes/architecture/BayesArchitectureRules.java`
- 규칙은 static 필드 대신 메서드로 노출(뼈대가 클래스 초기화에서 터지지 않게)
- REQ-ARCH-09: 클래스 위치와 패키지 대조는 뺐다. 단일 프로젝트에서는 의미가 없고, 패키지 허용 목록 규칙만 둔다
- REQ-ARCH-12: 폐기(ADR-0007). 빌드 파일 검사 `ModuleBuildFileRule`과 테스트 삭제
- 멀티모듈로 먼저 만들었다가 ADR-0007로 단일 프로젝트로 바꿨다. 테스트 내용은 그대로 두고 위치만 옮겼다
- gradle/eclipse-formatter.xml: enum 상수를 한 줄에 하나로 강제(`alignment_for_enum_constants`) - 이유: 기본값이 ErrorCode 상수를 한 줄로 합쳤다
- ArchitectureTest: REQ 태그는 ArchUnit 엔진이 읽는 `@ArchTag`로 단다
- 통합 테스트: Clock 빈 하나에 더해, 각 진입 클래스가 다른 진입 클래스를 스캔하지 않는지(`@SpringBootApplication` 빈이 자기 하나) 확인한다 (REQ-ARCH-21)
- spotlessApply가 확인받은 먼저 테스트의 줄바꿈을 바꿨다. 내용 변경은 없다
- 리뷰 반영(사용자 승인): REQ-ARCH-04에 java.sql, java.net.http 금지 추가, REQ-ARCH-15에 now(ZoneId) 금지와 Clock.system을 bayes.app.*.config로 제한, rootPackages의 allowEmptyShould 제거. 확인받은 테스트 파일에 위반 케이스 4건만 추가하고 기존 케이스는 그대로 둠
