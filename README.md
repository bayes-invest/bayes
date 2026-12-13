# bayes
공시는 사실을 과거는 맥락을 Bayes가 둘을 함께 전합니다.

## 구조
- `backend/` - Spring Boot 서버와 배치 (Java 21, 단일 Gradle 프로젝트)
- `research/` - 통계 교차검증 (Python, Gradle 빌드 밖)
- `docs/adr/` - 구조에 영향을 준 결정 기록
- `.claude/` - 개발 하네스 (규칙, 스킬, 훅, 요구사항 추적표)

```bash
cd backend && ./gradlew test        # 단위, 계약, 아키텍처 테스트 (도커 불필요)
cd backend && ./gradlew build       # 전체 빌드. 통합 테스트 포함 (도커 필요)
```
