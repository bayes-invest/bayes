# 테스트 코드 템플릿

## 단위 (먼저 쓰는 대표 형태)

```java
@Tag("REQ-STAT-08")
class D0ResolverTest {

    private final D0Resolver resolver = new D0Resolver(TradingCalendarFixture.평일만_거래일());

    @Nested
    @DisplayName("실시간 수집 공시의 D0를 판정할 때")
    class Realtime {

        @Test
        void 거래일_15시29분에_수집하면_당일이다() {
            // given
            LocalDateTime seenAt = LocalDateTime.of(2026, 9, 21, 15, 29);

            // when
            LocalDate d0 = resolver.resolve(seenAt);

            // then
            assertThat(d0).isEqualTo(LocalDate.of(2026, 9, 21));
        }

        @Test
        void 거래일_15시30분에_수집하면_다음_거래일이다() {
            // when & then
            assertThat(resolver.resolve(LocalDateTime.of(2026, 9, 21, 15, 30)))
                    .isEqualTo(LocalDate.of(2026, 9, 22));
        }
    }
}
```

기준 숫자(15:30)는 REQ에서 가져온다. 경계 바로 아래와 위를 둘 다 쓴다.

## 골든

```java
@Tag("REQ-CLS-10")
class DisclosureClassifierGoldenTest {

    @ParameterizedTest(name = "{0} → {1} / {2}")
    @CsvFileSource(resources = "/golden/expected.csv", numLinesToSkip = 1)
    void 실제_공시를_기대_유형과_숫자로_분류한다(
            String rceptNo,
            String type,
            String subType,
            BigDecimal amount
    ) {
        // given
        Disclosure disclosure = GoldenFixtures.load(rceptNo);

        // when
        ParseResult result = classifier.classify(disclosure);

        // then
        assertSoftly(s -> {
            s.assertThat(result.type().name()).isEqualTo(type);
            s.assertThat(result.subType()).isEqualTo(subType);
            s.assertThat(result.amount()).isEqualByComparingTo(amount);
        });
    }
}
```

## 계약 (WireMock)

```java
@Tag("REQ-COL-08")
@WireMockTest
class DartDisclosureSourceContractTest {

    @Test
    void 본문_status가_020이면_재시도하지_않는_외부_예외로_바꾼다(WireMockRuntimeInfo wm) {
        // given
        stubFor(get(urlPathEqualTo("/api/list.json"))
                .willReturn(okJson(Recorded.read("dart/list-status-020.json"))));

        // when & then
        assertThatThrownBy(() -> source(wm).fetchToday())
                .isInstanceOf(ExternalSourceException.class)
                .extracting(e -> ((ExternalSourceException) e).retryable())
                .isEqualTo(false);
    }
}
```

## 통합 (Testcontainers)

```java
@Tag("REQ-COL-03")
@BayesIntegrationTest
class CollectDuplicateIntegrationTest {

    @Test
    void 동시에_두_번_수집해도_이벤트는_공시당_한_번이다() {
        // given
        DartStub.오늘_공시_목록("dart/list-3-items.json");

        // when
        runConcurrently(2, () -> disclosureCommandService.collectToday());

        // then
        assertThat(events.of(DisclosureCollectedEvent.class)).hasSize(3);
    }
}
```

`@BayesIntegrationTest`는 PostgreSQL, Redis 컨테이너와 WireMock, 고정 `Clock`, 가짜 LLM을 묶은 메타 애노테이션이다 (골격 이슈에서 만든다).

## 배치 (재실행 동일성)

```java
@Tag("REQ-STAT-11")
class EventReturnJobTest {

    @Test
    void 같은_기준일로_두_번_실행해도_결과가_같다() throws Exception {
        // when
        launch(eventReturnJob, "baseDate", "2026-09-21");
        List<EventReturnRow> first = readAll();
        launch(eventReturnJob, "baseDate", "2026-09-21");

        // then
        assertThat(readAll()).containsExactlyElementsOf(first);
    }
}
```
