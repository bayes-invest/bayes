package bayes.app.batch.holiday;

import bayes.BayesIntegrationTest;
import bayes.app.batch.BatchApplication;
import bayes.app.batch.PublicDataStub;
import bayes.domain.calendar.Holiday;
import bayes.domain.calendar.port.HolidayRepository;
import bayes.domain.notify.AlertLevel;
import bayes.domain.notify.port.AdminAlert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Stream;

import static bayes.domain.calendar.fixture.HolidayFixture.응답_2026년;
import static bayes.domain.calendar.fixture.HolidayFixture.응답_2027년;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = BatchApplication.class)
@Import(HolidayJobIntegrationTest.Probes.class)
@Tag("REQ-DATA-16")
class HolidayJobIntegrationTest {

    private static final List<Holiday> BOTH_YEARS = Stream.concat(응답_2026년().stream(), 응답_2027년().stream()).toList();

    private final JobOperator jobOperator;
    private final Job holidayJob;
    private final HolidayRepository holidays;
    private final JdbcTemplate jdbc;
    private final Probes probes;

    HolidayJobIntegrationTest(
            JobOperator jobOperator,
            @Qualifier(HolidayJobConfig.JOB_NAME) Job holidayJob,
            HolidayRepository holidays,
            JdbcTemplate jdbc,
            Probes probes) {
        this.jobOperator = jobOperator;
        this.holidayJob = holidayJob;
        this.holidays = holidays;
        this.jdbc = jdbc;
        this.probes = probes;
    }

    @DynamicPropertySource
    static void 포털_주소를_WireMock으로(DynamicPropertyRegistry registry) {
        registry.add("client.public-data.base-url", PublicDataStub::baseUrl);
    }

    @BeforeEach
    void 휴일을_비우고_포털_응답을_준비한다() {
        jdbc.update("DELETE FROM holiday");
        probes.alerts.clear();
        PublicDataStub.reset();
        PublicDataStub.휴일(2026, "holiday/2026.json");
        PublicDataStub.휴일(2027, "holiday/2027.json");
    }

    private JobExecution 실행한다() throws Exception {
        return jobOperator.start(holidayJob, new JobParametersBuilder().addString("date", "2026-12-24")
                .addString("run", UUID.randomUUID().toString())
                .toJobParameters());
    }

    private List<Holiday> 저장된_휴일() {
        return holidays.findBetween(LocalDate.of(2025, 1, 1), LocalDate.of(2028, 12, 31));
    }

    @Test
    void 올해와_다음_해를_받고_두_번_돌려도_결과가_같다() throws Exception {
        // when
        JobExecution first = 실행한다();
        JobExecution second = 실행한다();

        // then
        assertSoftly(s -> {
            s.assertThat(first.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
            s.assertThat(저장된_휴일()).containsExactlyElementsOf(BOTH_YEARS);
            s.assertThat(probes.alerts).isEmpty();
        });
    }

    @Test
    void 한_해라도_받지_못하면_저장된_휴일을_두고_관리자에게_알린다() throws Exception {
        // given
        실행한다();
        PublicDataStub.휴일(2027, "holiday/empty.json");

        // when
        JobExecution failed = 실행한다();

        // then
        assertSoftly(s -> {
            s.assertThat(failed.getStatus()).isEqualTo(BatchStatus.FAILED);
            s.assertThat(저장된_휴일()).containsExactlyElementsOf(BOTH_YEARS);
            s.assertThat(probes.alerts)
                    .singleElement()
                    .satisfies(alert -> assertThat(alert).startsWith("ERROR ").contains(HolidayJobConfig.JOB_NAME));
        });
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {

        private final Queue<String> alerts = new ConcurrentLinkedQueue<>();

        @Bean
        @Primary
        AdminAlert recordingAdminAlert() {
            return (AlertLevel level, String title, String detail) -> alerts.add(level + " " + title + " " + detail);
        }
    }
}
