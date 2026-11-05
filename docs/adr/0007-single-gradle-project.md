# 0007. 단일 Gradle 프로젝트와 패키지 계층

- 상태: 채택
- 날짜: 2026-11-05
- 관련: ADR-0002, ADR-0005, ADR-0006, REQ-ARCH-12, REQ-ARCH-17, REQ-ARCH-21, REQ-TEST-04, #14

## 맥락
ADR-0006대로 골격을 만들자 Gradle 프로젝트 19개, 공통 설정용 `build-logic`(convention 플러그인 3개), 모듈마다 `build.gradle.kts`가 생겼다.
1인 프로젝트에서 구조를 파악하고 유지하기에 무겁다. 멀티모듈로 얻는 것은 두 가지였다.
- 모듈 경계를 컴파일 단계에서 막는다
- 실행 단위 3개(ADR-0005)를 각각의 jar로 만든다

경계는 같은 골격에서 만든 ArchUnit 규칙이 패키지 기준으로 이미 검사한다(REQ-ARCH-03~09, 15, 18). 위반 fixture로 규칙이 실제로 실패하는 것도 확인한다(REQ-ARCH-13).

## 결정
- 단일 Gradle 프로젝트로 한다. 빌드 파일은 루트 `build.gradle`(Groovy) 하나, 버전은 `gradle/libs.versions.toml`(ADR-0001 유지)
- 계층과 기능 모듈은 패키지로 나눈다: `bayes.{common | domain | persistence | messaging | client.<이름> | module.<이름> | app.<이름>}`
  - ADR-0002의 루트 패키지 규약을 두 가지 바꾼다. `com` 접두사를 뺀다(배포하는 라이브러리가 아니라 이름 충돌 상대가 없다). 기능 모듈을 `module.` 아래로 묶는다(ADR-0002가 기각한 이유 중 "모듈 디렉터리 이름과 어긋난다"가 디렉터리가 없어져 성립하지 않는다)
- 경계는 ArchUnit(`src/test/java/bayes/architecture`)이 지킨다. 위반은 컴파일이 아니라 `./gradlew test`에서 실패한다
- 실행 단위 3개는 프로세스로 유지한다(ADR-0005의 발송기 분리는 그대로). jar는 하나이고 `PropertiesLauncher`로 진입 클래스를 고른다
  - app-server: `java -jar bayes.jar` (기본 `ServerApplication`)
  - app-sender: `java -Dloader.main=bayes.app.sender.SenderApplication -jar bayes.jar`
  - app-batch: `java -Dloader.main=bayes.app.batch.BatchApplication -jar bayes.jar`
- 각 진입 클래스는 자기 패키지(`bayes.app.<이름>`)만 스캔하고, 필요한 기능 패키지는 각 기능 이슈에서 명시해 등록한다(REQ-BASE-04, 05)
- 소스 위치: `src/main`, `src/test`(단위, 계약, 아키텍처), `src/integrationTest`(저장소, 통합, 배치. 도커 필요)

## 대안과 기각 이유
| 대안 | 장점 | 단점 | 판단 |
|---|---|---|---|
| 단일 프로젝트 + ArchUnit | 빌드 파일 하나, 구조가 한눈에 보임, 첫 빌드가 빠름 | 경계 위반이 컴파일이 아니라 테스트에서 실패. 실행 단위마다 쓰지 않는 의존성도 jar에 들어감 | 채택 |
| 멀티모듈 19개 + build-logic (ADR-0006) | 컴파일 단계 차단, 실행 단위별 jar | 설정 파일과 디렉터리가 많아 1인 개발에 무거움 | 기각 |
| 멀티모듈 유지, build-logic만 루트 `subprojects {}`로 | 컴파일 차단 유지 | 모듈 디렉터리 19개는 그대로 | 기각 |
| 실행 단위별 bootJar 세 개를 한 프로젝트에서 | 프로세스별 jar 이름이 분명 | bootJar 태스크를 셋으로 나누는 빌드 코드가 늘어남 | 기각 |

## 영향
- ADR-0006: 모듈 디렉터리, `architecture-test` 모듈, 프로젝트 이름 접두사 결정을 대체한다. messaging 계층, Redis 위치는 패키지 기준으로 유지
- ADR-0005: "세 bootJar"를 "jar 하나, 진입 클래스 셋"으로 대체한다. 프로세스 분리는 유지
- REQ: ARCH-09 루트 패키지(`bayes`, `module.<이름>`), ARCH-12 폐기(모듈 빌드 파일 없음), ARCH-17 폐기 → ARCH-21 신설, TEST-01, 02, 04~07, 12, SUM-10, DB-01, BASE-29의 경로를 단일 프로젝트 경로로
- 규칙 파일의 `paths`를 패키지 경로로(`src/main/java/bayes/{패키지}/**`)
- 명세 §3, §4, §7.6 수정 (Notion, 사용자) 후 `sync-spec`
