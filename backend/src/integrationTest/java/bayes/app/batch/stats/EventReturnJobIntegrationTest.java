package bayes.app.batch.stats;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.domain.fixture.EventSeriesFixture;
import bayes.domain.fixture.TradingDaysFixture;
import bayes.fixture.StatsRows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// 2024-01-01 ~ 2025-12-31 평일 달력과 가상 지수. 공시는 모두 백필이고 접수일이 거래일이라 D0는 접수일이다.
// 대상 6건을 청크 크기 2로 세 번에 나눠 계산한다
@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@TestPropertySource(properties = "stats-batch.chunk-size=2")
@Tag("REQ-STAT-04")
@Tag("REQ-STAT-14")
@Tag("REQ-STAT-31")
class EventReturnJobIntegrationTest {

    private static final int D0_INDEX = 300;
    // daily_price.close는 소수 둘째 자리, market_index.close도 둘째 자리라 가상 시세가 반올림된다
    private static final double PRICE_ROUNDING = 1e-4;
    private static final String SELECT_RESULTS = "SELECT * FROM event_return ORDER BY rcept_no";

    private final JobOperator jobOperator;
    private final Job job;
    private final JdbcTemplate jdbc;
    private final List<LocalDate> days = TradingDaysFixture.이년치_평일();
    private final EventSeriesFixture normal = EventSeriesFixture.around(days, D0_INDEX);

    EventReturnJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(StatsJobConfig.EVENT_RETURN_JOB_NAME) Job job,
            JdbcTemplate jdbc) {
        this.jobOperator = jobOperator;
        this.job = job;
        this.jdbc = jdbc;
    }

    private static double abnormalAt(int offset) {
        return 0.001 * (offset + 2);
    }

    private LocalDate day(int offset) {
        return days.get(D0_INDEX + offset);
    }

    @BeforeEach
    void 달력_시세_공시를_준비한다() {
        StatsRows.비운다(jdbc);
        for (int offset = -1; offset <= 20; offset++) {
            normal.abnormal(offset, abnormalAt(offset));
        }
        StatsRows.지수(jdbc, normal.indexQuotes());
        StatsRows.시세(jdbc, "000010", normal.stockBars());
        StatsRows.시세(jdbc, "000020", EventSeriesFixture.around(days, D0_INDEX).stockBars());
        StatsRows.시세(jdbc, "000030", EventSeriesFixture.around(days, D0_INDEX).stockBars());

        // 접수일이 거래일인 백필 공시라 D0는 접수일이다 (REQ-STAT-03)
        // 000010: 정상 사건, 같은 사건의 정정, 기타 공시
        StatsRows.공시(jdbc, "20250221000001", "000010", "RIGHTS_ISSUE", day(0), false, null);
        StatsRows.공시(jdbc, "20250225000001", "000010", "RIGHTS_ISSUE", day(2), true, null);
        StatsRows.공시(jdbc, "20250226000001", "000010", "OTHER", day(3), false, null);
        // 000020: D0와 D+3의 중요 공시가 서로를 오염시킨다
        StatsRows.공시(jdbc, "20250221000002", "000020", "CB_ISSUE", day(0), false, null);
        StatsRows.공시(jdbc, "20250226000002", "000020", "BUYBACK", day(3), false, null);
        // 000030: 같은 날 대량보유 둘. 뒤의 것이 중복
        StatsRows.공시(jdbc, "20250221000003", "000030", "MAJOR_STAKE", day(0), false, null);
        StatsRows.공시(jdbc, "20250221000004", "000030", "MAJOR_STAKE", day(0), false, null);
        // 000040: 시세 없음
        StatsRows.공시(jdbc, "20250221000005", "000040", "SUPPLY_CONTRACT", day(0), false, null);
    }

    @AfterEach
    void 비운다() {
        StatsRows.비운다(jdbc);
    }

    private JobExecution 실행한다(LocalDate date, boolean recompute) throws Exception {
        return jobOperator.start(job,
                new JobParametersBuilder().addString(StatsJobParameters.PARAM_DATE, date.toString())
                        .addString(StatsJobParameters.PARAM_RECOMPUTE, String.valueOf(recompute))
                        .addString("run", UUID.randomUUID().toString())
                        .toJobParameters());
    }

    private Map<String, Object> 결과(String rceptNo) {
        return jdbc.queryForMap("SELECT * FROM event_return WHERE rcept_no = ?", rceptNo);
    }

    private Map<String, String> 제외_사유() {
        Map<String, String> rceptNoToReason = new HashMap<>();
        jdbc.query("SELECT rcept_no, excluded_reason FROM event_return",
                rs -> {
                    rceptNoToReason.put(rs.getString(1), String.valueOf(rs.getString(2)));
                });
        return rceptNoToReason;
    }

    @Nested
    @DisplayName("기준일로 실행하면")
    class Run {

        @Test
        @Tag("REQ-STAT-03")
        void 종목코드가_있는_공시_전부에_D0를_채운다() throws Exception {
            // when
            실행한다(days.getLast(), false);

            // then
            assertSoftly(s -> {
                s.assertThat(jdbc.queryForObject("SELECT count(*) FROM disclosure WHERE d0 IS NULL", Integer.class))
                        .isZero();
                s.assertThat(jdbc.queryForObject("SELECT d0 FROM disclosure WHERE rcept_no = '20250221000001'",
                        LocalDate.class)).isEqualTo(day(0));
                s.assertThat(jdbc.queryForObject("SELECT d0 FROM disclosure WHERE rcept_no = '20250226000002'",
                        LocalDate.class)).isEqualTo(day(3));
            });
        }

        @Test
        @Tag("REQ-STAT-11")
        void 청크보다_많은_사건을_계산하고_제외_사유를_남긴다() throws Exception {
            // when
            JobExecution execution = 실행한다(days.getLast(), false);

            // then
            assertSoftly(s -> {
                s.assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(제외_사유())
                        .containsExactlyInAnyOrderEntriesOf(Map.of("20250221000001", "null",
                                "20250221000002", "CONTAMINATED", "20250226000002", "CONTAMINATED", "20250221000003",
                                "null",
                                "20250221000004", "DUPLICATE", "20250221000005", "NO_PRICE"));
            });
        }

        @Test
        @Tag("REQ-STAT-09")
        void 정상_사건의_CAR는_초과수익률_합이고_complete다() throws Exception {
            // when
            실행한다(days.getLast(), false);

            // then
            Map<String, Object> row = 결과("20250221000001");
            double car20 = 0;
            for (int offset = 0; offset <= 20; offset++) {
                car20 += abnormalAt(offset);
            }
            double expected20 = car20;
            assertSoftly(s -> {
                s.assertThat(row.get("model")).isEqualTo("MARKET_MODEL");
                s.assertThat(row.get("market")).isEqualTo("KOSDAQ");
                s.assertThat(row.get("d0").toString()).isEqualTo(day(0).toString());
                s.assertThat((Double) row.get("car_0_0")).isCloseTo(abnormalAt(0), within(PRICE_ROUNDING));
                s.assertThat((Double) row.get("car_0_20")).isCloseTo(expected20, within(PRICE_ROUNDING));
                s.assertThat((Double) row.get("car_m1_0"))
                        .isCloseTo(abnormalAt(-1) + abnormalAt(0), within(PRICE_ROUNDING));
                s.assertThat(row.get("complete")).isEqualTo(true);
            });
        }

        @Test
        @Tag("REQ-STAT-29")
        void 같은_기준일로_다시_실행해도_행과_값이_같다() throws Exception {
            // given
            실행한다(days.getLast(), false);
            List<Map<String, Object>> first = jdbc.queryForList(SELECT_RESULTS);

            // when
            JobExecution second = 실행한다(days.getLast(), false);

            // then
            assertSoftly(s -> {
                s.assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                s.assertThat(jdbc.queryForList(SELECT_RESULTS)).isEqualTo(first);
            });
        }

        @Test
        @Tag("REQ-STAT-29")
        void recompute로_다시_계산해도_행과_값이_같다() throws Exception {
            // given
            실행한다(days.getLast(), false);
            List<Map<String, Object>> first = jdbc.queryForList(SELECT_RESULTS);

            // when
            실행한다(days.getLast(), true);

            // then
            assertSoftly(s -> s.assertThat(jdbc.queryForList(SELECT_RESULTS)).isEqualTo(first));
        }

        @Test
        @Tag("REQ-STAT-03")
        void 옛_규칙으로_정한_D0가_남아_있어도_recompute면_새_규칙으로_바뀐다() throws Exception {
            // given
            실행한다(days.getLast(), false);
            List<Map<String, Object>> expected = jdbc.queryForList(SELECT_RESULTS);
            jdbc.update("UPDATE disclosure SET d0 = ? WHERE rcept_no = '20250221000001'", day(1));
            jdbc.update("UPDATE event_return SET d0 = ?, car_0_0 = 0 WHERE rcept_no = '20250221000001'", day(1));

            // when
            실행한다(days.getLast(), true);

            // then
            assertSoftly(s -> {
                s.assertThat(jdbc.queryForObject("SELECT d0 FROM disclosure WHERE rcept_no = '20250221000001'",
                        LocalDate.class)).isEqualTo(day(0));
                s.assertThat(jdbc.queryForList(SELECT_RESULTS)).isEqualTo(expected);
            });
        }
    }

    @Nested
    @DisplayName("D+20 전 기준일로 실행하면")
    class Incomplete {

        @Test
        void complete가_아니고_뒤에_기준일을_늘려_실행하면_다시_계산해_complete가_된다() throws Exception {
            // given
            실행한다(day(19), false);
            Map<String, Object> early = 결과("20250221000001");

            // when
            실행한다(days.getLast(), false);

            // then
            Map<String, Object> later = 결과("20250221000001");
            assertSoftly(s -> {
                s.assertThat(early.get("complete")).isEqualTo(false);
                s.assertThat(early.get("car_0_20")).isNull();
                s.assertThat(early.get("car_0_5")).isNotNull();
                s.assertThat(early.get("ret_0_20")).isNull();
                s.assertThat(early.get("ret_0_5")).isNotNull();
                s.assertThat(later.get("complete")).isEqualTo(true);
                s.assertThat(later.get("car_0_20")).isNotNull();
                s.assertThat(later.get("ret_0_20")).isNotNull();
            });
        }
    }

    @Test
    @Tag("REQ-STAT-30")
    void 기준일이_오늘_이후면_실행_기록_없이_거절한다() {
        // when & then
        assertThatThrownBy(() -> 실행한다(LocalDate.of(2999, 1, 1), false))
                .isInstanceOf(InvalidJobParametersException.class);
    }
}
