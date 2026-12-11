# [PLAN-54] 실시간 경로의 유형별 통계 조회와 캐시

> 이슈: #54 / 브랜치: feat/54-type-stat-lookup
> 요구사항: REQ-STAT-23, REQ-STAT-24, REQ-STAT-25 (참고: REQ-STAT-01, REQ-STAT-21, REQ-STAT-27, REQ-ARCH-05, REQ-DB-14, REQ-GATE-10)

## 목표
발송 메시지와 웹이 공시의 유형 통계를 계산 없이 `type_stat`에서 꺼내 쓸 수 있도록, Redis 캐시 -> DB 순서의 조회(REQ-STAT-23), 시장별 표본이 부족할 때의 ALL 대체(REQ-STAT-24), 집계 후 캐시 무효화(REQ-STAT-25)를 만든다.
게이트 1의 GATE-10(공시 발생부터 통계 조회까지 1초 이내)을 잴 조회 경로가 이것이다.

## 영향 범위
- 신규: `bayes.domain.stats.TypeStat` - `type_stat` 한 행 (유형, 세부 유형, 시장, 창, 평균, 중앙값, 양(+) 비율, 표준편차, t값, 표본 수, 기간, visible)
- 신규: `bayes.domain.stats.StatMarket` - KOSPI, KOSDAQ, ALL (`type_stat.market`)
- 신규: `bayes.domain.stats.StatChoice` - 고른 통계 한 행과 "전체 시장 기준" 여부
- 신규: `bayes.domain.stats.TypeStatLookup` - 시장 통계를 먼저 보고 표본이 부족하면 ALL로 대체하는 조회 진입점
- 신규: `bayes.domain.stats.port.TypeStatQuery` - (유형, 세부 유형, 시장) 키의 통계 행 조회 포트
- 신규: `bayes.domain.stats.port.TypeStatCache` - 통계 캐시 무효화 포트
- 신규: `bayes.persistence.CachedTypeStatQuery` - `TypeStatQuery` 구현. Redis 키 `stat:{type}:{sub}:{market}`(TTL 24시간)를 먼저 보고, 없으면 `type_stat`에서 읽어 채운다
- 신규: `bayes.persistence.RedisTypeStatCache` - `TypeStatCache` 구현. `stat:*` 키를 지운다
- 신규: `bayes.app.server.config.StatsLookupConfig` - `TypeStatLookup` 빈 연결
- 수정: `bayes.persistence.sql.StatsSql` - 키별 통계 행 조회 SQL
- 수정: `bayes.app.batch.stats.TypeStatTasklet`, `StatsJobConfig` - 집계 뒤 캐시 무효화 (`typeStatJob`, `dailyStatJob`이 같은 스텝을 쓴다)
- 수정: `.claude/spec/requirements.md` - REQ-STAT-23, 24, 25 상태
- 메시지 문구("전체 시장 기준" 표시 문장)는 만들지 않는다. 조회 결과에 여부만 싣고, 문구는 발송, 웹 이슈에서 `Disclaimer`, 템플릿과 함께 정한다

## 구현 계획
> 조회 진입점을 domain에 둔다: 통계를 쓰는 곳은 발송 메시지 조립(notifier)과 웹(web) 모듈인데, 모듈끼리 참조할 수 없어(REQ-ARCH-05) module/stats의 서비스를 부를 수 없다. 대체 규칙은 판단 로직이라 persistence가 아니라 domain에 둔다.

1. **domain 값**: `TypeStat`, `StatMarket`(`static StatMarket from(Market market)`), `StatChoice(TypeStat stat, boolean allMarketBasis)` record (REQ-DB-14)
2. **domain 포트**: `TypeStatQuery` (REQ-STAT-23)
   ```java
   /** 키의 통계 행(창별)을 돌려준다. 행이 없으면 빈 목록. */
   List<TypeStat> find(DisclosureTypeCode type, String subType, StatMarket market);
   ```
   `TypeStatCache` - `void evictAll()` (REQ-STAT-25, 실패 계약은 D3)
3. **domain 판정**: `TypeStatLookup` (REQ-STAT-24, REQ-STAT-21)
   ```java
   public TypeStatLookup(TypeStatQuery query)
   public Optional<StatChoice> find(DisclosureTypeCode type, String subType, Market market, int win)
   ```
   그 시장의 `win` 행 표본이 `TypeStatRule.MIN_VISIBLE_SAMPLE`(30) 이상이면 그 행(`allMarketBasis = false`), 아니면 ALL의 `win` 행 표본이 30 이상이면 ALL 행(`true`), 둘 다 아니면 빈 값(노출하지 않음). 판정 단위는 D1
4. **persistence**: `CachedTypeStatQuery` - Redis에서 키를 읽고, 없으면 `StatsSql`로 `type_stat`을 읽어 JSON으로 TTL 24시간 저장. 행이 없는 키도 빈 목록으로 저장해 같은 키의 DB 조회를 반복하지 않는다. Redis 장애 처리는 D2 (REQ-STAT-23)
   `RedisTypeStatCache` - `stat:*` 키를 SCAN으로 찾아 지운다. 다른 접두어(`collector:seen:`, `quota:`) 키는 건드리지 않는다 (REQ-STAT-25)
5. **app-server 설정**: `StatsLookupConfig`가 `new TypeStatLookup(query)`를 빈으로 등록한다. 지금은 부르는 곳이 없고, 발송 메시지 조립과 웹 이슈가 이 빈을 쓴다
6. **app-batch**: `TypeStatTasklet`이 `aggregate`(트랜잭션 커밋) 뒤 `TypeStatCache.evictAll()`을 부른다. 무효화 실패 처리는 D3 (REQ-STAT-25, REQ-STAT-27)
7. **추적표**: REQ-STAT-23, 24, 25 상태. REQ-STAT-01은 실시간 경로에 실제 호출자가 생기는 발송 이슈까지 WIP로 둔다

알려진 한계: 배치가 집계를 커밋하기 직전에 DB를 읽은 조회가 무효화 뒤에 캐시를 채우면, 그 키는 TTL(24시간)까지 옛 통계를 준다. 창은 DB 한 번 읽는 시간이고, 통계는 하루 한 번 바뀌어 영향이 작다고 보고 막지 않는다.

범위 밖: 세부 유형 표본이 부족할 때 유형 전체('-')로 대체하는 규칙은 REQ에 없다. 세부 유형은 4단계 상세 파서가 채우므로 그 계획에서 묻는다. Redis 포트 구현 위치의 ArchUnit 규칙(REQ-ARCH-19)은 이 이슈에서 다루지 않는다.

## 결정 필요
> 2026-12-11 사용자 결정: D1 ~ D4 모두 추천안

- [x] D1. ALL 대체 판정 단위 - **A. 창마다 따로 판정한다** (창 5는 시장 통계, 창 20은 ALL처럼 섞일 수 있고, 여부를 창마다 돌려준다) / B. 한 시장 키의 4개 창 중 하나라도 30건 미만이면 4개 창 모두 ALL. visible(REQ-STAT-21)이 창 단위이고, 창 안 거래정지로 창마다 표본 수가 다를 수 있다. 발송 메시지는 5일 창 하나만 쓴다(REQ-SND-25). 추천 A
- [x] D2. 조회 중 Redis 장애 - **A. DB에서 읽고 캐시 쓰기는 건너뛴다(경고 로그)** / B. 예외를 올려 호출자가 처리한다. 기존 Redis 어댑터(수집 중복 판정 REQ-COL-11, KRX 호출 상한 REQ-STAT-38)도 Redis가 죽으면 서비스를 막지 않는 쪽이다. 스프링 Redis 타임아웃이 1초라 장애 중에는 조회가 1초 넘게 걸릴 수 있다. 추천 A
- [x] D3. 캐시 무효화 실패 - **A. 스텝을 실패로 끝낸다** (잡 실패 관리자 알림. 같은 파라미터로 다시 돌리면 집계부터 다시 하고 무효화한다, 집계는 다시 돌려도 같다) / B. 경고 로그만 남기고 성공. 옛 통계가 TTL(최대 24시간) 동안 남고 아무도 모른다. 추천 A
- [x] D4. GATE-10 측정 - **A. 이 이슈는 조회 경로까지 만든다. GATE-10은 게이트 1 판정 analysis 이슈에서 로컬 백필 DB와 Redis로 조회 시간(캐시 적중, 미적중)을 재서 판정 근거로 남긴다. "공시 발생"을 어느 시점으로 볼지도 그 이슈에서 판정 기준과 함께 정한다** / B. 이 이슈에서 분류 완료 이벤트를 받아 통계를 조회하고 `first_seen_at`부터 조회 끝까지를 Micrometer 타이머로 남기는 리스너를 module/stats에 둔다. B는 실시간 경로에 실제 조회가 생기지만, 발송 이슈에서 notifier가 통계를 다시 조회하므로 측정 전용 경로로 남는다. 추천 A

## 검증

> 먼저 테스트 확인: 완료 (2026-12-11)

| REQ | 계층 | 순서 | 테스트 파일 | 시나리오 |
|---|---|---|---|---|
| REQ-STAT-24, REQ-STAT-21 | 단위 | 먼저 | `src/test/java/bayes/domain/stats/TypeStatLookupTest.java` | 메모리 가짜 `TypeStatQuery`로. 시장 표본 30건이면 시장 통계(전체 시장 기준 아님), 29건이면 ALL 통계(전체 시장 기준). 시장 행이 없으면 ALL. ALL도 29건이면 빈 값, 30건이면 ALL. 창 5는 시장 30건, 창 20은 시장 29건이면 창 5는 시장, 창 20은 ALL(D1). 코스피, 코스닥이 각각 자기 시장 키로 조회된다 |
| REQ-STAT-23 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/CachedTypeStatQueryIntegrationTest.java` | 캐시가 없으면 DB 행을 돌려주고 `stat:{type}:{sub}:{market}` 키를 TTL 24시간 이하로 남긴다. 캐시가 있으면 DB를 바꿔도 캐시 값을 준다. 행이 없는 키는 빈 목록. Redis가 닫힌 포트면 DB 값을 준다(D2). 서버 컨텍스트의 `TypeStatLookup` 빈으로 시장 29건 -> ALL 대체가 끝까지 이어진다 |
| REQ-STAT-25 | 저장소 | 나중 | `src/integrationTest/java/bayes/persistence/RedisTypeStatCacheIntegrationTest.java` | `stat:*` 키를 모두 지우고 `collector:seen:*`, `quota:*` 키는 남긴다. 키가 없어도 실패하지 않는다 |
| REQ-STAT-25, REQ-STAT-27 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/TypeStatJobIntegrationTest.java` (수정) | 잡이 끝나면 미리 넣어 둔 `stat:*` 키가 없다. 두 번 돌려도 결과가 같다(기존) |
| REQ-STAT-25 | 배치 | 나중 | `src/integrationTest/java/bayes/app/batch/stats/TypeStatCacheEvictFailureIntegrationTest.java` | 무효화가 실패하면(실패 주입) 스텝과 잡이 FAILED, 같은 파라미터로 다시 돌리면 COMPLETED(D3) |

## Deviation Log
- 뼈대: `src/main/java/bayes/domain/stats/{StatMarket, TypeStatLookup}.java`(메서드가 `UnsupportedOperationException`). 값만 있는 `TypeStat`, `StatChoice` record와 포트 `TypeStatQuery`는 그대로 둔다
- `src/main/java/bayes/persistence/CachedTypeStatQuery.java`: Spring 빈 `JsonMapper`를 주입받지 않고 자체 `JsonMapper`를 쓴다 - 이유: 캐시 형식이 앱 전역 Jackson 설정에 따라 바뀌지 않게, 그리고 Jackson 자동 설정이 없는 `ServerConfigurationBindingTest` 조립에서도 persistence 빈이 뜨게
- `TypeStatTasklet`: 스텝에 트랜잭션 관리자를 두지 않아(Spring Batch 6 기본 `ResourcelessTransactionManager`) 집계가 저장소 트랜잭션에서 커밋된 뒤 무효화한다. 계획대로이고, 스텝에 트랜잭션 관리자를 넣으면 순서가 깨지므로 클래스 Javadoc에 남겼다
- `CachedTypeStatQuery`: 캐시 값을 읽을 수 없으면(JSON 해석 실패) DB에서 읽고 캐시를 다시 쓴다 - 이유: 배포 사이에 `TypeStat` 모양이 바뀌어도 조회가 실패하지 않게. 계획에 없던 동작이고 통합 테스트가 있다
- 리뷰 반영(logic): REQ-STAT-24의 "전체 시장 기준" 표시 의무를 REQ-SND-25, REQ-WEB-04에 붙였다. 이 이슈는 대체 여부(`allMarketBasis`)까지만 만들고 표시는 발송, 웹 이슈가 자기 REQ 태그로 검증한다. `subType` null을 `-`로 바꾸는 곳은 호출자를 만드는 발송 이슈에서 정한다
- 테스트 데이터: `src/test/java/bayes/domain/fixture/TypeStatFixture.java`. `visible`은 REQ-STAT-21대로 표본 30건 이상이면 true로 채운다
