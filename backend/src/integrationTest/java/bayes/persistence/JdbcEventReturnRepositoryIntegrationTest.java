package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.market.Market;
import bayes.domain.stats.Cars;
import bayes.domain.stats.EventCandidate;
import bayes.domain.stats.EventDayRow;
import bayes.domain.stats.EventModel;
import bayes.domain.stats.EventReturn;
import bayes.domain.stats.EventTarget;
import bayes.domain.stats.ExcludedReason;
import bayes.domain.stats.PriceChanges;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-STAT-31")
class JdbcEventReturnRepositoryIntegrationTest {

    private static final LocalDate BASE_DATE = LocalDate.of(2025, 3, 31);
    private static final LocalDate OLD = LocalDate.of(2025, 1, 2);
    private static final LocalDate RECENT = LocalDate.of(2025, 3, 20);

    private final JdbcEventReturnRepository repository;
    private final JdbcTemplate jdbc;

    JdbcEventReturnRepositoryIntegrationTest(JdbcEventReturnRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 비운다() {
        StatsRows.비운다(jdbc);
    }

    @AfterEach
    void 다른_테스트를_위해_비운다() {
        StatsRows.비운다(jdbc);
    }

    private static EventReturn 결과(LocalDate d0, boolean complete) {
        return new EventReturn(d0, Market.KOSPI, EventModel.MARKET_MODEL, new Cars(0.01, 0.02, null, null),
                new Cars(0.011, 0.021, null, null), new PriceChanges(0.012, -0.022, null, null), null, complete);
    }

    @Nested
    @DisplayName("D0를 정할 공시 조회는")
    @Tag("REQ-STAT-04")
    class EventDays {

        @BeforeEach
        void 공시를_준비한다() {
            StatsRows.공시(jdbc, "20250102000001", "005930", "RIGHTS_ISSUE", OLD, false, LocalDate.of(2025, 1, 3));
            StatsRows.공시(jdbc, "20250102000002", "005930", "OTHER", OLD, false, null);
            StatsRows.공시(jdbc, "20250102000003", null, "OTHER", OLD, false, null);
            StatsRows.공시(jdbc, "20250320000001", "000660", "CB_ISSUE", RECENT, false, LocalDate.of(2025, 3, 21));
        }

        @Test
        void 종목코드가_있고_D0가_없거나_최근_접수인_공시만_돌려준다() {
            // when
            List<EventDayRow> rows = repository.findEventDaysAfter(null, LocalDate.of(2025, 3, 1), false, 10);

            // then
            assertThat(rows).extracting(EventDayRow::rceptNo).containsExactly("20250102000002", "20250320000001");
        }

        @Test
        void all이면_종목코드가_있는_공시_전부를_돌려준다() {
            // when
            List<EventDayRow> rows = repository.findEventDaysAfter(null, LocalDate.of(2025, 3, 1), true, 10);

            // then
            assertThat(rows).extracting(EventDayRow::rceptNo)
                    .containsExactly("20250102000001", "20250102000002", "20250320000001");
        }

        @Test
        void 청크_경계에서_빠지거나_겹치지_않는다() {
            // when
            List<String> seen = new ArrayList<>();
            String last = null;
            List<EventDayRow> page;
            while (!(page = repository.findEventDaysAfter(last, LocalDate.of(2025, 3, 1), true, 2)).isEmpty()) {
                page.forEach(row -> seen.add(row.rceptNo()));
                last = page.getLast().rceptNo();
            }

            // then
            assertThat(seen).containsExactly("20250102000001", "20250102000002", "20250320000001");
        }

        @Test
        void D0를_쓰면_바뀐_행만_센다() {
            // when
            int first = repository.assignEventDays(
                    Map.of("20250102000001", LocalDate.of(2025, 1, 3), "20250102000002", LocalDate.of(2025, 1, 3)));
            int second = repository.assignEventDays(Map.of("20250102000002", LocalDate.of(2025, 1, 3)));

            // then
            assertSoftly(s -> {
                s.assertThat(first).isOne();
                s.assertThat(second).isZero();
                s.assertThat(jdbc.queryForObject("SELECT d0 FROM disclosure WHERE rcept_no = '20250102000002'",
                        LocalDate.class)).isEqualTo(LocalDate.of(2025, 1, 3));
            });
        }
    }

    @Nested
    @DisplayName("계산 대상 조회는")
    class Targets {

        @BeforeEach
        void 공시를_준비한다() {
            StatsRows.공시(jdbc, "20250102000001", "000660", "RIGHTS_ISSUE", OLD, false, LocalDate.of(2025, 1, 3));
            StatsRows.공시(jdbc, "20250102000002", "005930", "CB_ISSUE", OLD, false, LocalDate.of(2025, 1, 3));
            StatsRows.공시(jdbc, "20250102000003", "005930", "MAJOR_STAKE", OLD, false, LocalDate.of(2025, 1, 3));
            StatsRows.공시(jdbc, "20250102000004", "000660", "BUYBACK", OLD, false, LocalDate.of(2025, 1, 3));
            // 대상이 아닌 공시: 정정, OTHER, D0 없음, D0가 기준일 뒤
            StatsRows.공시(jdbc, "20250102000005", "005930", "RIGHTS_ISSUE", OLD, true, LocalDate.of(2025, 1, 3));
            StatsRows.공시(jdbc, "20250102000006", "005930", "OTHER", OLD, false, LocalDate.of(2025, 1, 3));
            StatsRows.공시(jdbc, "20250102000007", "005930", "BUYBACK", OLD, false, null);
            StatsRows.공시(jdbc, "20250331000001", "005930", "BUYBACK", BASE_DATE, false, LocalDate.of(2025, 4, 1));
        }

        @Test
        @Tag("REQ-STAT-11")
        void 정정_OTHER_D0_없음_기준일_뒤는_빼고_종목코드_접수번호_순이다() {
            // when
            List<EventTarget> targets = repository.findTargetsAfter(null, null, BASE_DATE, false, 10);

            // then
            assertThat(targets).extracting(EventTarget::rceptNo)
                    .containsExactly("20250102000001", "20250102000004", "20250102000002", "20250102000003");
        }

        @Test
        void complete인_결과는_빼고_미완_결과와_D0가_바뀐_결과는_다시_고른다() {
            // given
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), true), "20250102000004",
                    결과(LocalDate.of(2025, 1, 3), false), "20250102000002", 결과(LocalDate.of(2025, 1, 2), true)));

            // when
            List<EventTarget> targets = repository.findTargetsAfter(null, null, BASE_DATE, false, 10);

            // then
            assertThat(targets).extracting(EventTarget::rceptNo)
                    .containsExactly("20250102000004", "20250102000002", "20250102000003");
        }

        @Test
        @Tag("REQ-STAT-41")
        void complete여도_CAR만_있고_주가_변화가_비어_있으면_다시_고른다() {
            // given: 주가 변화를 모르는 옛 버전이 저장한 행
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), true), "20250102000004",
                    결과(LocalDate.of(2025, 1, 3), true)));
            jdbc.update("UPDATE event_return SET ret_0_0 = NULL, ret_0_1 = NULL WHERE rcept_no = '20250102000001'");

            // when
            List<EventTarget> targets = repository.findTargetsAfter(null, null, BASE_DATE, false, 10);

            // then
            assertThat(targets).extracting(EventTarget::rceptNo)
                    .containsExactly("20250102000001", "20250102000002", "20250102000003");
        }

        @Test
        void recompute면_complete인_결과도_다시_고른다() {
            // given
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), true)));

            // when & then
            assertThat(repository.findTargetsAfter(null, null, BASE_DATE, true, 10)).hasSize(4);
        }

        @Test
        void 종목코드_접수번호_커서가_청크_경계에서_빠지거나_겹치지_않는다() {
            // when
            List<String> seen = new ArrayList<>();
            String lastStock = null;
            String lastRceptNo = null;
            List<EventTarget> page;
            while (!(page = repository.findTargetsAfter(lastStock, lastRceptNo, BASE_DATE, false, 3)).isEmpty()) {
                page.forEach(target -> seen.add(target.rceptNo()));
                lastStock = page.getLast().stockCode();
                lastRceptNo = page.getLast().rceptNo();
            }

            // then
            assertThat(seen).containsExactly("20250102000001", "20250102000004", "20250102000002", "20250102000003");
        }

        @Test
        @Tag("REQ-STAT-11")
        void 후보는_종목별로_정정을_포함하고_OTHER와_D0_없는_공시는_뺀다() {
            // when
            Map<String, List<EventCandidate>> candidates = repository.findCandidates(List.of("005930"), BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(candidates).containsOnlyKeys("005930");
                s.assertThat(candidates.get("005930"))
                        .extracting(EventCandidate::rceptNo, EventCandidate::type, EventCandidate::correction,
                                EventCandidate::important)
                        .containsExactly(
                                org.assertj.core.groups.Tuple.tuple("20250102000002", DisclosureTypeCode.CB_ISSUE,
                                        false, true),
                                org.assertj.core.groups.Tuple.tuple("20250102000003", DisclosureTypeCode.MAJOR_STAKE,
                                        false, false),
                                org.assertj.core.groups.Tuple.tuple("20250102000005", DisclosureTypeCode.RIGHTS_ISSUE,
                                        true, true));
            });
        }
    }

    @Nested
    @DisplayName("결과 저장은")
    @Tag("REQ-STAT-29")
    class Upsert {

        @BeforeEach
        void 공시를_준비한다() {
            StatsRows.공시(jdbc, "20250102000001", "005930", "RIGHTS_ISSUE", OLD, false, LocalDate.of(2025, 1, 3));
        }

        private Map<String, Object> 행() {
            return jdbc.queryForMap("SELECT * FROM event_return WHERE rcept_no = '20250102000001'");
        }

        @Test
        void 같은_값으로_두_번_써도_행과_값이_같다() {
            // given
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), false)));
            Map<String, Object> first = 행();

            // when
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), false)));

            // then
            assertSoftly(s -> {
                s.assertThat(행()).isEqualTo(first);
                s.assertThat(jdbc.queryForObject("SELECT count(*) FROM event_return", Integer.class)).isOne();
                s.assertThat(first.get("car_0_1")).isEqualTo(0.02);
                s.assertThat(first.get("car_m1_0")).isEqualTo(0.011);
                s.assertThat(first.get("car_0_5")).isNull();
            });
        }

        @Test
        @Tag("REQ-DB-13")
        @Tag("REQ-STAT-41")
        void 실제_주가_변화는_창마다_저장하고_다시_쓰면_덮어쓴다() {
            // given
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), false)));
            Map<String, Object> first = 행();
            EventReturn later = new EventReturn(LocalDate.of(2025, 1, 3), Market.KOSPI, EventModel.MARKET_MODEL,
                    new Cars(0.01, 0.02, 0.03, 0.04), Cars.empty(), new PriceChanges(0.1, 0.2, 0.3, 0.4), null, true);

            // when
            repository.upsertAll(Map.of("20250102000001", later));

            // then
            Map<String, Object> second = 행();
            assertSoftly(s -> {
                s.assertThat(first.get("ret_0_0")).isEqualTo(0.012);
                s.assertThat(first.get("ret_0_1")).isEqualTo(-0.022);
                s.assertThat(first.get("ret_0_5")).isNull();
                s.assertThat(first.get("ret_0_20")).isNull();
                s.assertThat(second.get("ret_0_0")).isEqualTo(0.1);
                s.assertThat(second.get("ret_0_1")).isEqualTo(0.2);
                s.assertThat(second.get("ret_0_5")).isEqualTo(0.3);
                s.assertThat(second.get("ret_0_20")).isEqualTo(0.4);
            });
        }

        @Test
        @Tag("REQ-STAT-14")
        void 제외_결과는_시장과_모형과_CAR를_비우고_사유를_남긴다() {
            // given
            EventReturn excluded = new EventReturn(LocalDate.of(2025, 1, 3), null, null, Cars.empty(), Cars.empty(),
                    PriceChanges.empty(), ExcludedReason.NO_PRICE, true);

            // when
            repository.upsertAll(Map.of("20250102000001", 결과(LocalDate.of(2025, 1, 3), false)));
            repository.upsertAll(Map.of("20250102000001", excluded));

            // then
            Map<String, Object> row = 행();
            assertSoftly(s -> {
                s.assertThat(row.get("excluded_reason")).isEqualTo("NO_PRICE");
                s.assertThat(row.get("market")).isNull();
                s.assertThat(row.get("model")).isNull();
                s.assertThat(row.get("car_0_0")).isNull();
                s.assertThat(row.get("ret_0_0")).isNull();
                s.assertThat(row.get("complete")).isEqualTo(true);
            });
        }
    }
}
