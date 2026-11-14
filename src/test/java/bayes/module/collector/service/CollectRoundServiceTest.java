package bayes.module.collector.service;

import bayes.common.error.ErrorCode;
import bayes.common.error.ExternalSource;
import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.DisclosurePage;
import bayes.domain.disclosure.RawDisclosure;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureSource;
import bayes.domain.disclosure.port.SeenFilter;
import bayes.domain.event.DisclosureCollectedEvent;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.collector.dto.CollectFailureReaction;
import bayes.module.collector.dto.CollectResult;
import bayes.module.collector.fixture.MutableClock;
import bayes.module.collector.fixture.PollPropertiesFixture;
import bayes.module.collector.fixture.RoundPropertiesFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static bayes.common.error.ErrorCode.EXTERNAL_AUTH_FAILED;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;
import static bayes.domain.fixture.RawDisclosureFixture.코넥스;
import static bayes.domain.fixture.RawDisclosureFixture.코스피;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class CollectRoundServiceTest {

    // 2026-11-16 월. 06:00은 안전망 시간(07:00~20:00) 밖이라 일반 회차만 돈다
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 16);
    private static final LocalDate TUESDAY = LocalDate.of(2026, 11, 17);
    private static final LocalDateTime OFF_PEAK = MONDAY.atTime(6, 0);
    private static final LocalDateTime PEAK = MONDAY.atTime(10, 0);

    private final MutableClock clock = MutableClock.at(OFF_PEAK);
    private final FakeSource source = new FakeSource(clock);
    private final FakeRepository repository = new FakeRepository();
    private final FakeSeenFilter seenFilter = new FakeSeenFilter();
    private final List<String> alerts = new ArrayList<>();
    private final List<Object> events = new ArrayList<>();

    private final CollectRoundService service = new CollectRoundService(
            source,
            repository,
            seenFilter,
            (AdminAlert) (level, title, detail) -> alerts.add(level + " " + title),
            new RoundPlanner(PollPropertiesFixture.명세_기준(), RoundPropertiesFixture.명세_기준()),
            new CollectFailurePolicy(PollPropertiesFixture.명세_기준()),
            TransactionOperations.withoutTransaction(),
            events::add,
            clock,
            RoundPropertiesFixture.명세_기준());

    private static List<RawDisclosure> 신규_코스피_두_건(int pageNo) {
        return List.of(코스피(pageNo + "-a"), 코스피(pageNo + "-b"));
    }

    private static ExternalSourceException DART_실패(ErrorCode errorCode, boolean retryable, String status) {
        return new ExternalSourceException(errorCode, ExternalSource.DART, retryable, null, status);
    }

    @Nested
    @DisplayName("새 공시를 등록할 때")
    @Tag("REQ-COL-15")
    @Tag("REQ-BASE-44")
    class Register {

        @Test
        void 처음_본_상장사_행만_저장하고_새로_저장된_건만_이벤트를_발행한다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("A"), 코넥스("B"), 코스피("C")));
            repository.alreadyStored("C");

            // when
            CollectResult result = service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(result.registered()).isEqualTo(1);
                s.assertThat(repository.stored).containsExactlyInAnyOrder("A", "C");
                s.assertThat(events).containsExactly(new DisclosureCollectedEvent("A"));
                s.assertThat(result.failure()).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("본 것으로 표시할 때")
    @Tag("REQ-COL-10")
    class MarkSeen {

        @Test
        void 저장했거나_이미_있거나_비상장인_행을_모두_본_것으로_표시한다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("A"), 코넥스("B"), 코스피("C")));
            repository.alreadyStored("C");

            // when
            service.collectRound();

            // then
            assertThat(seenFilter.seen).containsExactlyInAnyOrder("A", "B", "C");
        }

        @Test
        void 저장에_실패한_행은_본_것으로_표시하지_않는다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("A"), 코스피("C")));
            repository.failOn("C");

            // when & then
            assertThatThrownBy(service::collectRound).isInstanceOf(IllegalStateException.class);
            assertThat(seenFilter.seen).doesNotContain("C");
        }
    }

    @Nested
    @DisplayName("본 것 판정에 실패해 모든 행이 신규로 보일 때")
    @Tag("REQ-COL-11")
    class SeenFilterDown {

        @Test
        void 최대_5페이지까지_읽고_이미_저장된_공시의_이벤트는_다시_발행하지_않는다() {
            // given
            source.pages(MONDAY, 10, IntStream.rangeClosed(1, 10)
                    .mapToObj(CollectRoundServiceTest::신규_코스피_두_건)
                    .toArray(List[]::new));
            repository.alreadyStoredAll(source.allRceptNos());
            seenFilter.down();

            // when
            CollectResult result = service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(result.pagesRead()).isEqualTo(5);
                s.assertThat(events).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("DART 호출이 실패하면")
    @Tag("REQ-COL-20")
    @Tag("REQ-COL-21")
    class Failure {

        @Test
        void 호출_한도_초과는_회차를_멈추고_알림을_보내고_다음_주기를_10분_이상으로_늘린다() {
            // given
            source.pages(MONDAY, 3, 신규_코스피_두_건(1), 신규_코스피_두_건(2), 신규_코스피_두_건(3));
            source.failAt(2, DART_실패(EXTERNAL_RATE_LIMITED, false, "020"));

            // when
            CollectResult result = service.collectRound();

            // then
            CollectFailureReaction reaction = result.failure().orElseThrow();
            assertSoftly(s -> {
                s.assertThat(source.calls).hasSize(2);
                s.assertThat(reaction.minNextInterval()).isEqualTo(Duration.ofMinutes(10));
                s.assertThat(reaction.stopCollection()).isFalse();
                s.assertThat(alerts).hasSize(1);
                s.assertThat(alerts.get(0)).startsWith(AlertLevel.ERROR.name());
            });
        }

        @Test
        void 인증_실패는_알림을_보내고_수집을_멈추는_반응을_돌려준다() {
            // given
            source.failAt(1, DART_실패(EXTERNAL_AUTH_FAILED, false, "010"));

            // when
            CollectResult result = service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(result.failure()).hasValueSatisfying(r -> assertThat(r.stopCollection()).isTrue());
                s.assertThat(alerts).hasSize(1);
            });
        }

        @Test
        void 재시도를_다_쓴_일시_장애는_알림_없이_회차를_포기한다() {
            // given
            source.failAt(1, DART_실패(EXTERNAL_UNAVAILABLE, true, null));

            // when
            CollectResult result = service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(result.failure()).hasValueSatisfying(r -> {
                    assertThat(r.stopCollection()).isFalse();
                    assertThat(r.minNextInterval()).isZero();
                });
                s.assertThat(alerts).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("회차 시간 상한을 지킬 때 (일반 45초, 안전망 120초)")
    @Tag("REQ-COL-18")
    @Tag("REQ-COL-32")
    class TimeLimit {

        @Test
        void 일반_회차는_시작_후_44초에는_다음_페이지를_읽는다() {
            // given
            source.pages(MONDAY, 10, IntStream.rangeClosed(1, 10)
                    .mapToObj(CollectRoundServiceTest::신규_코스피_두_건)
                    .toArray(List[]::new));
            source.eachCallTakes(Duration.ofSeconds(22));

            // when
            CollectResult result = service.collectRound();

            // then: 0초, 22초, 44초에 읽고 66초에 멈춘다
            assertThat(result.pagesRead()).isEqualTo(3);
        }

        @Test
        void 일반_회차는_시작_후_45초가_되면_남은_페이지를_읽지_않는다() {
            // given
            source.pages(MONDAY, 10, IntStream.rangeClosed(1, 10)
                    .mapToObj(CollectRoundServiceTest::신규_코스피_두_건)
                    .toArray(List[]::new));
            source.eachCallTakes(Duration.ofMillis(22_500));

            // when
            CollectResult result = service.collectRound();

            // then: 0초, 22.5초에 읽고 45초에 멈춘다
            assertThat(result.pagesRead()).isEqualTo(2);
        }

        @Test
        void 안전망은_5페이지를_넘겨_120초가_될_때까지_읽는다() {
            // given
            clock.setTo(PEAK);
            source.pages(MONDAY, 20, IntStream.rangeClosed(1, 20)
                    .mapToObj(CollectRoundServiceTest::신규_코스피_두_건)
                    .toArray(List[]::new));
            source.eachCallTakes(Duration.ofSeconds(20));

            // when
            CollectResult result = service.collectRound();

            // then: 0, 20, 40, 60, 80, 100초에 읽고 120초에 멈춘다
            assertThat(result.pagesRead()).isEqualTo(6);
        }
    }

    @Nested
    @DisplayName("날짜가 바뀐 뒤 첫 회차에서")
    @Tag("REQ-COL-33")
    class DateChanged {

        @Test
        void 전날_목록을_끝까지_읽은_뒤_당일_목록을_읽는다() {
            // given
            clock.setTo(MONDAY.atTime(23, 55));
            source.pages(MONDAY, 2, 신규_코스피_두_건(1), 신규_코스피_두_건(2));
            service.collectRound();
            source.calls.clear();
            seenFilter.seen.clear();
            clock.setTo(TUESDAY.atTime(0, 5));
            source.pages(TUESDAY, 1, List.of(코스피("T")));

            // when
            service.collectRound();

            // then
            assertThat(source.calls).containsExactly(MONDAY + "#1", MONDAY + "#2", TUESDAY + "#1");
        }
    }

    @Nested
    @DisplayName("전날 읽기가 끝나지 못하면")
    @Tag("REQ-COL-33")
    class PreviousDayRetry {

        @Test
        void 다음_회차에서_전날_목록을_다시_읽고_끝까지_읽은_뒤에는_당일만_읽는다() {
            // given: 월 23:55 회차 뒤, 화 00:05 회차의 전날 읽기가 DART 점검으로 실패
            clock.setTo(MONDAY.atTime(23, 55));
            source.pages(MONDAY, 1, List.of(코스피("M")));
            source.pages(TUESDAY, 1, List.of(코스피("T")));
            service.collectRound();
            source.calls.clear();
            clock.setTo(TUESDAY.atTime(0, 5));
            source.failAt(1, DART_실패(EXTERNAL_UNAVAILABLE, true, "800"));
            service.collectRound();

            // when
            source.calls.clear();
            source.clearFailures();
            clock.setTo(TUESDAY.atTime(0, 15));
            service.collectRound();
            List<String> retried = List.copyOf(source.calls);
            source.calls.clear();
            clock.setTo(TUESDAY.atTime(0, 25));
            service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(retried).containsExactly(MONDAY + "#1", TUESDAY + "#1");
                s.assertThat(source.calls).containsExactly(TUESDAY + "#1");
            });
        }
    }

    @Nested
    @DisplayName("저장할 수 없는 행을 만나면")
    @Tag("REQ-COL-35")
    class UnstorableRow {

        @Test
        void 필수_값이_빠진_행은_건너뛰고_알린_뒤_본_것으로_두고_나머지는_저장한다() {
            // given
            RawDisclosure noCorpName = new RawDisclosure("X", "00126380", null, "005930", "Y", "주요사항보고서(유상증자결정)",
                    "테스트회사", MONDAY, "유");
            source.pages(MONDAY, 1, List.of(코스피("A"), noCorpName, 코스피("C")));

            // when
            CollectResult result = service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(result.registered()).isEqualTo(2);
                s.assertThat(repository.stored).containsExactlyInAnyOrder("A", "C");
                s.assertThat(alerts).hasSize(1);
                s.assertThat(seenFilter.seen).contains("X");
            });
        }

        @Test
        void DB_제약을_어긴_행은_건너뛰고_알린_뒤_본_것으로_두고_나머지는_저장한다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("A"), 코스피("C"), 코스피("D")));
            repository.failOn("C", new DataIntegrityViolationException("value too long"));

            // when
            CollectResult result = service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(result.registered()).isEqualTo(2);
                s.assertThat(repository.stored).containsExactlyInAnyOrder("A", "D");
                s.assertThat(alerts).hasSize(1);
                s.assertThat(seenFilter.seen).contains("C");
            });
        }

        @Test
        void DB_연결_장애는_회차를_멈추고_알린다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("A"), 코스피("C")));
            repository.failOn("C", new DataAccessResourceFailureException("connection refused"));

            // when & then
            assertThatThrownBy(service::collectRound).isInstanceOf(DataAccessResourceFailureException.class);
            assertSoftly(s -> {
                s.assertThat(alerts).hasSize(1);
                s.assertThat(seenFilter.seen).doesNotContain("C");
            });
        }
    }

    @Nested
    @DisplayName("전날 읽기가 실패해도")
    @Tag("REQ-COL-33")
    class PreviousDayIsolation {

        private void 월요일_밤_회차를_마친다() {
            clock.setTo(MONDAY.atTime(23, 55));
            service.collectRound();
            source.calls.clear();
            alerts.clear();
        }

        @Test
        void 다시_해도_안_되는_오류면_알리고_전날을_포기한_채_당일을_읽는다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("M")));
            source.pages(TUESDAY, 1, List.of(코스피("T")));
            월요일_밤_회차를_마친다();
            source.failAt(1, DART_실패(ErrorCode.EXTERNAL_BAD_RESPONSE, false, null));

            // when
            clock.setTo(TUESDAY.atTime(0, 5));
            CollectResult result = service.collectRound();
            List<String> firstCalls = List.copyOf(source.calls);
            source.calls.clear();
            source.clearFailures();
            clock.setTo(TUESDAY.atTime(0, 15));
            service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(firstCalls).containsExactly(MONDAY + "#1", TUESDAY + "#1");
                s.assertThat(result.failure()).isEmpty();
                s.assertThat(repository.stored).contains("T");
                s.assertThat(alerts).hasSize(1);
                s.assertThat(source.calls).containsExactly(TUESDAY + "#1");
            });
        }

        @Test
        void 일시_장애면_당일을_읽고_다음_회차에서_전날을_다시_읽는다() {
            // given
            source.pages(MONDAY, 1, List.of(코스피("M")));
            source.pages(TUESDAY, 1, List.of(코스피("T")));
            월요일_밤_회차를_마친다();
            source.failAt(1, DART_실패(EXTERNAL_UNAVAILABLE, true, null));

            // when
            clock.setTo(TUESDAY.atTime(0, 5));
            service.collectRound();
            List<String> firstCalls = List.copyOf(source.calls);
            source.calls.clear();
            source.clearFailures();
            clock.setTo(TUESDAY.atTime(0, 15));
            service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(firstCalls).containsExactly(MONDAY + "#1", TUESDAY + "#1");
                s.assertThat(alerts).isEmpty();
                s.assertThat(source.calls).startsWith(MONDAY + "#1");
            });
        }

        @Test
        void 전날이_시간_상한에_걸려도_당일은_자기_시간으로_읽고_다음_회차에서_전날을_다시_읽는다() {
            // given: 월요일 목록 20페이지, 호출마다 20초라 전날 전체 읽기는 120초 상한에서 끊긴다
            source.pages(MONDAY, 20, IntStream.rangeClosed(1, 20)
                    .mapToObj(CollectRoundServiceTest::신규_코스피_두_건)
                    .toArray(List[]::new));
            source.pages(TUESDAY, 1, List.of(코스피("T")));
            월요일_밤_회차를_마친다();
            source.eachCallTakes(Duration.ofSeconds(20));

            // when
            clock.setTo(TUESDAY.atTime(0, 5));
            service.collectRound();
            List<String> firstCalls = List.copyOf(source.calls);
            source.calls.clear();
            clock.setTo(TUESDAY.atTime(0, 15));
            service.collectRound();

            // then
            assertSoftly(s -> {
                s.assertThat(firstCalls).hasSize(7).endsWith(TUESDAY + "#1");
                s.assertThat(repository.stored).contains("T");
                s.assertThat(source.calls).startsWith(MONDAY + "#1");
            });
        }
    }

    private static final class FakeSource implements DisclosureSource {

        private final MutableClock clock;
        private final Map<LocalDate, List<DisclosurePage>> datePages = new HashMap<>();
        private final List<String> calls = new ArrayList<>();
        private final Map<Integer, ExternalSourceException> failures = new HashMap<>();
        private Duration callDuration = Duration.ZERO;

        private FakeSource(MutableClock clock) {
            this.clock = clock;
        }

        @SafeVarargs
        final void pages(LocalDate date, int totalPage, List<RawDisclosure>... rowsByPage) {
            List<DisclosurePage> pages = new ArrayList<>();
            for (int i = 0; i < rowsByPage.length; i++) {
                pages.add(new DisclosurePage(i + 1, totalPage, rowsByPage[i]));
            }
            datePages.put(date, pages);
        }

        void failAt(int callNo, ExternalSourceException e) {
            failures.put(callNo, e);
        }

        void clearFailures() {
            failures.clear();
        }

        void eachCallTakes(Duration duration) {
            callDuration = duration;
        }

        Set<String> allRceptNos() {
            Set<String> all = new HashSet<>();
            datePages.values().forEach(pages -> pages.forEach(p -> p.rows().forEach(r -> all.add(r.rceptNo()))));
            return all;
        }

        @Override
        public DisclosurePage fetchPage(LocalDate date, int pageNo) {
            calls.add(date + "#" + pageNo);
            clock.advance(callDuration);
            ExternalSourceException failure = failures.get(calls.size());
            if (failure != null) {
                throw failure;
            }
            List<DisclosurePage> pages = datePages.getOrDefault(date, List.of());
            return pageNo <= pages.size() ? pages.get(pageNo - 1) : new DisclosurePage(pageNo, 0, List.of());
        }
    }

    private static final class FakeRepository implements DisclosureRepository {

        private final Set<String> stored = new HashSet<>();
        private String failOn;
        private RuntimeException failure;

        void alreadyStored(String rceptNo) {
            stored.add(rceptNo);
        }

        void alreadyStoredAll(Collection<String> rceptNos) {
            stored.addAll(rceptNos);
        }

        void failOn(String rceptNo) {
            failOn(rceptNo, new IllegalStateException("저장 실패"));
        }

        void failOn(String rceptNo, RuntimeException e) {
            failOn = rceptNo;
            failure = e;
        }

        @Override
        public boolean insertIfAbsent(Disclosure disclosure) {
            if (disclosure.getRceptNo().equals(failOn)) {
                throw failure;
            }
            return stored.add(disclosure.getRceptNo());
        }
    }

    private static final class FakeSeenFilter implements SeenFilter {

        private final Set<String> seen = new HashSet<>();
        private boolean down;

        void down() {
            down = true;
        }

        @Override
        public Set<String> unseen(LocalDate date, Collection<String> rceptNos) {
            Set<String> unseen = new HashSet<>(rceptNos);
            if (!down) {
                unseen.removeAll(seen);
            }
            return unseen;
        }

        @Override
        public void markSeen(LocalDate date, Collection<String> rceptNos) {
            seen.addAll(rceptNos);
        }
    }
}
