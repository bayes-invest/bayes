package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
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
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-STAT-22")
class JdbcTypeStatRepositoryIntegrationTest {

    private static final LocalDate BASE_DATE = LocalDate.of(2025, 12, 31);
    private static final LocalDate FIRST_D0 = LocalDate.of(2025, 1, 2);

    private final JdbcTypeStatRepository repository;
    private final JdbcTemplate jdbc;
    private int sequence;

    JdbcTypeStatRepositoryIntegrationTest(JdbcTypeStatRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void 비운다() {
        StatsRows.비운다(jdbc);
        sequence = 0;
    }

    @AfterEach
    void 다른_테스트를_위해_비운다() {
        StatsRows.비운다(jdbc);
    }

    /** 공시 하나와 그 이벤트 수익률을 넣는다. D0는 넣은 순서대로 하루씩 뒤다. */
    private String 사건(String type, String market, Double car0, Double car1, String reason, boolean complete) {
        return 사건(type, market, car0, car1, reason, complete, false);
    }

    private String 사건(
            String type,
            String market,
            Double car0,
            Double car1,
            String reason,
            boolean complete,
            boolean correction) {
        sequence++;
        String rceptNo = String.format("2025%010d", sequence);
        LocalDate d0 = FIRST_D0.plusDays(sequence - 1);
        StatsRows.공시(jdbc, rceptNo, String.format("%06d", sequence), type, d0.minusDays(1), correction, d0);
        StatsRows.이벤트_수익률(jdbc, rceptNo, d0, market, car0, car1, null, null, reason, complete);
        return rceptNo;
    }

    private Map<String, Object> 통계(String type, String market, int win) {
        return jdbc.queryForMap(
                "SELECT * FROM type_stat WHERE type_code = ? AND sub_type = '-' AND market = ? AND win = ?",
                type, market, win);
    }

    // PostgreSQL percentile_cont의 정의: 정렬한 값에서 (n - 1) × p 위치를 선형 보간한다
    private static double percentileCont(double[] sorted, double p) {
        double position = (sorted.length - 1) * p;
        int lower = (int) Math.floor(position);
        int upper = (int) Math.ceil(position);
        return sorted[lower] + (sorted[upper] - sorted[lower]) * (position - lower);
    }

    @Nested
    @DisplayName("값 100개를 집계하면")
    class Values {

        private final double[] values = new double[100];

        @BeforeEach
        void 극단값이_있는_100건을_넣는다() {
            for (int i = 0; i < values.length; i++) {
                values[i] = (i - 50) * 0.001;
            }
            values[0] = -0.9;
            values[1] = -0.5;
            values[98] = 0.7;
            values[99] = 1.2;
            values[50] = 0.0;
            for (double value : values) {
                사건("RIGHTS_ISSUE", "KOSPI", value, null, null, true);
            }
            repository.aggregate(BASE_DATE);
        }

        @Test
        @Tag("REQ-STAT-16")
        void mean_car는_상하위_1퍼센트_분위로_깎은_평균이다() {
            // given
            double[] sorted = values.clone();
            Arrays.sort(sorted);
            double lo = percentileCont(sorted, 0.01);
            double hi = percentileCont(sorted, 0.99);
            double expected = Arrays.stream(values).map(v -> Math.min(Math.max(v, lo), hi)).average().orElseThrow();

            // when & then
            assertThat((Double) 통계("RIGHTS_ISSUE", "KOSPI", 0).get("mean_car")).isCloseTo(expected, within(1e-12));
        }

        @Test
        @Tag("REQ-STAT-17")
        void median_car는_깎지_않은_값의_중앙값이다() {
            // given
            double[] sorted = values.clone();
            Arrays.sort(sorted);

            // when & then
            assertThat((Double) 통계("RIGHTS_ISSUE", "KOSPI", 0).get("median_car"))
                    .isCloseTo((sorted[49] + sorted[50]) / 2, within(1e-12));
        }

        @Test
        @Tag("REQ-STAT-18")
        void win_rate는_0보다_큰_비율이고_0은_승이_아니다() {
            // given
            long wins = Arrays.stream(values).filter(v -> v > 0).count();

            // when & then
            assertThat((Double) 통계("RIGHTS_ISSUE", "KOSPI", 0).get("win_rate")).isCloseTo(wins / 100.0,
                    within(1e-12));
        }

        @Test
        @Tag("REQ-STAT-19")
        void t_stat은_평균을_표준오차로_나눈_값이다() {
            // given
            Map<String, Object> row = 통계("RIGHTS_ISSUE", "KOSPI", 0);
            double mean = (Double) row.get("mean_car");
            double std = (Double) row.get("std_car");

            // when & then
            assertSoftly(s -> {
                s.assertThat(std).isPositive();
                s.assertThat((Double) row.get("t_stat")).isCloseTo(mean / (std / Math.sqrt(100)), within(1e-9));
                s.assertThat(row.get("sample_n")).isEqualTo(100);
            });
        }

        @Test
        @Tag("REQ-STAT-20")
        void period는_표본_D0의_최소와_최대다() {
            // when
            Map<String, Object> row = 통계("RIGHTS_ISSUE", "KOSPI", 0);

            // then
            assertSoftly(s -> {
                s.assertThat(row.get("period_from").toString()).isEqualTo(FIRST_D0.toString());
                s.assertThat(row.get("period_to").toString()).isEqualTo(FIRST_D0.plusDays(99).toString());
            });
        }

        @Test
        void 값이_없는_창은_행을_만들지_않는다() {
            // when & then
            assertThat(jdbc.queryForObject("SELECT count(*) FROM type_stat WHERE win = 1", Integer.class)).isZero();
        }
    }

    @Nested
    @DisplayName("표본 수와 노출")
    @Tag("REQ-STAT-21")
    class Visible {

        @Test
        void 표본_29건이면_visible이_false이고_30건이면_true다() {
            // given
            for (int i = 0; i < 29; i++) {
                사건("CB_ISSUE", "KOSDAQ", 0.01 * (i % 5), null, null, true);
            }
            for (int i = 0; i < 30; i++) {
                사건("BUYBACK", "KOSDAQ", 0.01 * (i % 5), null, null, true);
            }

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(통계("CB_ISSUE", "KOSDAQ", 0).get("visible")).isEqualTo(false);
                s.assertThat(통계("CB_ISSUE", "KOSDAQ", 0).get("sample_n")).isEqualTo(29);
                s.assertThat(통계("BUYBACK", "KOSDAQ", 0).get("visible")).isEqualTo(true);
                s.assertThat(통계("BUYBACK", "KOSDAQ", 0).get("sample_n")).isEqualTo(30);
            });
        }
    }

    @Nested
    @DisplayName("집계 대상")
    class Sample {

        @Test
        @Tag("REQ-STAT-15")
        void ALL은_KOSPI와_KOSDAQ을_합친_표본이다() {
            // given
            사건("SUPPLY_CONTRACT", "KOSPI", 0.01, null, null, true);
            사건("SUPPLY_CONTRACT", "KOSPI", 0.03, null, null, true);
            사건("SUPPLY_CONTRACT", "KOSDAQ", -0.02, null, null, true);

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(통계("SUPPLY_CONTRACT", "KOSPI", 0).get("sample_n")).isEqualTo(2);
                s.assertThat(통계("SUPPLY_CONTRACT", "KOSDAQ", 0).get("sample_n")).isEqualTo(1);
                s.assertThat(통계("SUPPLY_CONTRACT", "ALL", 0).get("sample_n")).isEqualTo(3);
                s.assertThat(통계("SUPPLY_CONTRACT", "KOSDAQ", 0).get("std_car")).isNull();
                s.assertThat(통계("SUPPLY_CONTRACT", "KOSDAQ", 0).get("t_stat")).isNull();
            });
        }

        @Test
        @Tag("REQ-STAT-12")
        void 제외_사유가_있거나_complete가_아니거나_정정인_사건은_빠진다() {
            // given
            사건("STOCK_CANCEL", "KOSPI", 0.01, null, null, true);
            사건("STOCK_CANCEL", "KOSPI", 0.5, null, "CONTAMINATED", true);
            사건("STOCK_CANCEL", "KOSPI", 0.5, null, "DUPLICATE", true);
            사건("STOCK_CANCEL", "KOSPI", 0.5, null, null, false);
            사건("STOCK_CANCEL", "KOSPI", 0.5, null, null, true, true);

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(통계("STOCK_CANCEL", "KOSPI", 0).get("sample_n")).isEqualTo(1);
                s.assertThat((Double) 통계("STOCK_CANCEL", "KOSPI", 0).get("mean_car"))
                        .isCloseTo(0.01,
                                within(1e-12));
            });
        }

        @Test
        @Tag("REQ-STAT-09")
        void 창마다_값이_있는_사건만_센다() {
            // given
            사건("BONUS_ISSUE", "KOSPI", 0.01, 0.02, null, true);
            사건("BONUS_ISSUE", "KOSPI", 0.03, null, null, true);

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(통계("BONUS_ISSUE", "KOSPI", 0).get("sample_n")).isEqualTo(2);
                s.assertThat(통계("BONUS_ISSUE", "KOSPI", 1).get("sample_n")).isEqualTo(1);
            });
        }

        @Test
        void 기준일_뒤_D0는_빠진다() {
            // given
            사건("MAJOR_STAKE", "KOSPI", 0.01, null, null, true);
            사건("MAJOR_STAKE", "KOSPI", 0.03, null, null, true);

            // when
            repository.aggregate(FIRST_D0);

            // then
            assertThat(통계("MAJOR_STAKE", "KOSPI", 0).get("sample_n")).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("세부 유형이 있으면")
    @Tag("REQ-STAT-15")
    class SubTypes {

        private String 상세가_있는_사건(Double car0, String subType, String confidence) {
            String rceptNo = 사건("RIGHTS_ISSUE", "KOSDAQ", car0, null, null, true);
            jdbc.update("UPDATE disclosure SET sub_type = ?, confidence = ? WHERE rcept_no = ?", subType, confidence,
                    rceptNo);
            return rceptNo;
        }

        private Map<String, Object> 세부_통계(String subType, String market) {
            return jdbc.queryForMap(
                    "SELECT * FROM type_stat WHERE type_code = 'RIGHTS_ISSUE' AND sub_type = ? AND market = ? AND win = 0",
                    subType, market);
        }

        @Test
        void 세부_유형별_행을_더하고_유형_전체_행에는_모든_사건이_들어간다() {
            // given
            상세가_있는_사건(0.03, "THIRD_PARTY", "CERTAIN");
            상세가_있는_사건(0.01, "THIRD_PARTY", "CERTAIN");
            상세가_있는_사건(-0.05, "SHAREHOLDER", "CERTAIN");
            사건("RIGHTS_ISSUE", "KOSPI", 0.02, null, null, true);

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(세부_통계("THIRD_PARTY", "KOSDAQ").get("sample_n")).isEqualTo(2);
                s.assertThat((Double) 세부_통계("THIRD_PARTY", "ALL").get("median_car")).isCloseTo(0.02, within(1e-12));
                s.assertThat((Double) 세부_통계("SHAREHOLDER", "ALL").get("mean_car")).isCloseTo(-0.05, within(1e-12));
                s.assertThat(통계("RIGHTS_ISSUE", "ALL", 0).get("sample_n")).isEqualTo(4);
                s.assertThat(통계("RIGHTS_ISSUE", "KOSDAQ", 0).get("sample_n")).isEqualTo(3);
            });
        }

        @Test
        void UNCERTAIN인_사건은_유형_전체에만_들어간다() {
            // given
            상세가_있는_사건(0.01, "THIRD_PARTY", "UNCERTAIN");
            상세가_있는_사건(0.02, "MIXED", "UNCERTAIN");
            상세가_있는_사건(0.03, null, "UNCERTAIN");

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(jdbc.queryForList("SELECT DISTINCT sub_type FROM type_stat", String.class))
                        .containsExactly("-");
                s.assertThat(통계("RIGHTS_ISSUE", "ALL", 0).get("sample_n")).isEqualTo(3);
            });
        }

        @Test
        @Tag("REQ-STAT-21")
        void 표본_하한은_세부_유형마다_따로_본다() {
            // given
            for (int i = 0; i < 29; i++) {
                상세가_있는_사건(0.001 * i, "THIRD_PARTY", "CERTAIN");
            }
            for (int i = 0; i < 30; i++) {
                상세가_있는_사건(0.001 * i, "SHAREHOLDER", "CERTAIN");
            }

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(세부_통계("THIRD_PARTY", "ALL").get("visible")).isEqualTo(false);
                s.assertThat(세부_통계("SHAREHOLDER", "ALL").get("visible")).isEqualTo(true);
            });
        }

        @Test
        @Tag("REQ-STAT-29")
        void 세부_유형이_사라지면_그_행만_지운다() {
            // given
            String rceptNo = 상세가_있는_사건(0.01, "THIRD_PARTY", "CERTAIN");
            repository.aggregate(BASE_DATE);
            jdbc.update("UPDATE disclosure SET sub_type = NULL, confidence = NULL WHERE rcept_no = ?", rceptNo);

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertThat(jdbc.queryForList("SELECT sub_type || market FROM type_stat ORDER BY 1", String.class))
                    .containsExactlyInAnyOrder("-ALL", "-KOSDAQ");
        }
    }

    @Nested
    @DisplayName("실제 주가 변화와 구간별 건수")
    @Tag("REQ-STAT-42")
    class PriceChange {

        private void 주가_변화가_있는_사건(double car0, double ret0) {
            String rceptNo = 사건("RIGHTS_ISSUE", "KOSPI", car0, null, null, true);
            jdbc.update("UPDATE event_return SET ret_0_0 = ? WHERE rcept_no = ?", ret0, rceptNo);
        }

        private List<Integer> 구간별_건수(String column) {
            return jdbc.queryForList("SELECT unnest(" + column + ") FROM type_stat WHERE market = 'KOSPI' AND win = 0",
                    Integer.class);
        }

        @Test
        void 경계_값은_위_구간에_들어가고_바로_아래_값은_아래_구간에_들어간다() {
            // given
            double below = 1e-9;
            for (double edge : new double[]{-0.15, -0.10, -0.05, 0, 0.05, 0.10, 0.15}) {
                주가_변화가_있는_사건(0.01, edge);
                주가_변화가_있는_사건(0.01, edge - below);
            }

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(구간별_건수("ret_bins")).containsExactly(1, 2, 2, 2, 2, 2, 2, 1);
                s.assertThat(구간별_건수("car_bins")).containsExactly(0, 0, 0, 0, 14, 0, 0, 0);
                s.assertThat(통계("RIGHTS_ISSUE", "KOSPI", 0).get("sample_n")).isEqualTo(14);
            });
        }

        @Test
        void 변동이_0인_사건은_0보다_큰_비율에서_빠지고_0_이상_5퍼센트_미만_구간에_들어간다() {
            // given
            주가_변화가_있는_사건(0.01, 0);
            주가_변화가_있는_사건(0.01, 0.02);
            주가_변화가_있는_사건(0.01, -0.02);
            주가_변화가_있는_사건(0.01, 0.07);

            // when
            repository.aggregate(BASE_DATE);

            // then
            Map<String, Object> row = 통계("RIGHTS_ISSUE", "KOSPI", 0);
            assertSoftly(s -> {
                s.assertThat((Double) row.get("ret_win_rate")).isCloseTo(0.5, within(1e-12));
                s.assertThat((Double) row.get("win_rate")).isCloseTo(1.0, within(1e-12));
                s.assertThat(구간별_건수("ret_bins")).containsExactly(0, 0, 0, 1, 2, 1, 0, 0);
            });
        }

        @Test
        void 평균만_상하위_1퍼센트로_깎고_중앙값과_구간별_건수는_깎지_않는다() {
            // given
            double[] values = new double[100];
            for (int i = 0; i < values.length; i++) {
                values[i] = (i - 50) * 0.001;
            }
            values[0] = -0.9;
            values[99] = 1.2;
            for (double value : values) {
                주가_변화가_있는_사건(0.01, value);
            }
            double lo = percentileCont(values, 0.01);
            double hi = percentileCont(values, 0.99);
            double expected = Arrays.stream(values).map(v -> Math.min(Math.max(v, lo), hi)).average().orElseThrow();

            // when
            repository.aggregate(BASE_DATE);

            // then
            Map<String, Object> row = 통계("RIGHTS_ISSUE", "KOSPI", 0);
            assertSoftly(s -> {
                s.assertThat((Double) row.get("mean_ret")).isCloseTo(expected, within(1e-12));
                s.assertThat((Double) row.get("median_ret")).isCloseTo((values[49] + values[50]) / 2, within(1e-12));
                s.assertThat((Double) row.get("mean_car")).isCloseTo(0.01, within(1e-12));
                s.assertThat(구간별_건수("ret_bins")).containsExactly(1, 0, 0, 49, 49, 0, 0, 1);
            });
        }
    }

    @Nested
    @DisplayName("다시 집계하면")
    @Tag("REQ-STAT-29")
    class Rerun {

        // 배열 컬럼은 드라이버 객체끼리 같지 않아 글자로 바꿔 비교한다
        private List<String> 모든_행() {
            return jdbc.queryForList(
                    "SELECT CAST(to_json(t) AS text) FROM type_stat t ORDER BY type_code, sub_type, market, win",
                    String.class);
        }

        @Test
        void 같은_입력이면_행과_값이_같다() {
            // given
            List<String> rceptNos = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                rceptNos.add(사건("RIGHTS_ISSUE", i % 2 == 0 ? "KOSPI" : "KOSDAQ", 0.001 * i, 0.002 * i, null, true));
            }
            repository.aggregate(BASE_DATE);
            List<String> first = 모든_행();

            // when
            int written = repository.aggregate(BASE_DATE);

            // then
            assertSoftly(s -> {
                s.assertThat(모든_행()).isEqualTo(first);
                s.assertThat(written).isEqualTo(6);
                s.assertThat(rceptNos).hasSize(40);
            });
        }

        @Test
        void 표본이_사라진_키의_행은_지운다() {
            // given
            String rceptNo = 사건("CB_ISSUE", "KOSPI", 0.01, null, null, true);
            repository.aggregate(BASE_DATE);
            jdbc.update("UPDATE event_return SET excluded_reason = 'CONTAMINATED' WHERE rcept_no = ?", rceptNo);

            // when
            repository.aggregate(BASE_DATE);

            // then
            assertThat(jdbc.queryForObject("SELECT count(*) FROM type_stat", Integer.class)).isZero();
        }
    }
}
