package bayes.app.server.config;

import bayes.client.dart.DartClientConfiguration;
import bayes.client.dart.DartProperties;
import bayes.client.telegram.LoggingAdminAlert;
import bayes.client.telegram.TelegramAdminAlert;
import bayes.client.telegram.TelegramAdminProperties;
import bayes.client.telegram.TelegramClientConfiguration;
import bayes.domain.disclosure.port.DisclosureRepository;
import bayes.domain.disclosure.port.DisclosureSource;
import bayes.domain.disclosure.port.SeenFilter;
import bayes.domain.notify.port.AdminAlert;
import bayes.module.collector.config.CollectorPollProperties;
import bayes.module.collector.config.CollectorRoundProperties;
import bayes.module.collector.scheduler.CollectorPollScheduler;
import bayes.module.collector.service.CollectRoundService;
import bayes.persistence.PersistenceConfiguration;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Duration;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

// application.yml을 읽어 수집 모듈을 조립한다. DB, Redis, 잠금은 가짜로 바꿔 도커 없이 돈다
class ServerConfigurationBindingTest {

    private static final String API_KEY = "DART_API_KEY=TESTKEYNOTREAL00000000000000000000000000";

    private static final String ADMIN_BOT_TOKEN = "TELEGRAM_ADMIN_BOT_TOKEN=123456789:TESTTOKENNOTREAL_abc-DEF0123456789xyz";

    private static final String ADMIN_CHAT_ID = "TELEGRAM_ADMIN_CHAT_ID=-1001234567890";

    // 개발자 셸의 SPRING_PROFILES_ACTIVE(local 등)가 기본 설정 파일 검증을 바꾸지 않게 프로필을 비운다
    private static final String NO_PROFILE = "spring.profiles.active=";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withPropertyValues(NO_PROFILE, ADMIN_BOT_TOKEN, ADMIN_CHAT_ID)
            .withUserConfiguration(CollectorWiring.class);

    @Nested
    @DisplayName("기본 설정 파일로 조립할 때")
    @Tag("REQ-BASE-04")
    @Tag("REQ-BASE-05")
    class Wiring {

        @Test
        void 수집_모듈과_포트_구현이_하나씩_등록된다() {
            runner.withPropertyValues(API_KEY).run(context -> {
                // then
                assertThat(context).hasNotFailed();
                assertSoftly(s -> {
                    s.assertThat(context.getBeansOfType(CollectorPollScheduler.class)).hasSize(1);
                    s.assertThat(context.getBeansOfType(CollectRoundService.class)).hasSize(1);
                    s.assertThat(context.getBeansOfType(DisclosureSource.class)).hasSize(1);
                    s.assertThat(context.getBeansOfType(DisclosureRepository.class)).hasSize(1);
                    s.assertThat(context.getBeansOfType(SeenFilter.class)).hasSize(1);
                    s.assertThat(context.getBeansOfType(AdminAlert.class)).hasSize(1);
                });
            });
        }
    }

    @Nested
    @DisplayName("관리자 알림 구현을 고를 때")
    @Tag("REQ-BASE-05")
    class AdminAlertProvider {

        @Test
        void 기본_설정_파일은_텔레그램_구현_하나만_등록한다() {
            runner.withPropertyValues(API_KEY).run(context -> {
                // then
                assertThat(context).hasNotFailed();
                assertThat(context.getBeansOfType(AdminAlert.class)).hasSize(1);
                assertThat(context.getBean(AdminAlert.class)).isInstanceOf(TelegramAdminAlert.class);
            });
        }

        @Test
        void provider가_logging이면_로그_구현_하나만_등록한다() {
            runner.withPropertyValues(API_KEY, "bayes.admin-alert.provider=logging").run(context -> {
                // then
                assertThat(context).hasNotFailed();
                assertThat(context.getBeansOfType(AdminAlert.class)).hasSize(1);
                assertThat(context.getBean(AdminAlert.class)).isInstanceOf(LoggingAdminAlert.class);
            });
        }

        @Test
        @Tag("REQ-BASE-36")
        void 기본_설정에서_관리자_봇_토큰이_없으면_기동이_실패한다() {
            runner.withPropertyValues(API_KEY, "TELEGRAM_ADMIN_BOT_TOKEN=")
                    .run(context -> assertThat(context).hasFailed());
        }
    }

    @Nested
    @DisplayName("설정 값을 바인딩할 때")
    @Tag("REQ-BASE-36")
    class Binding {

        @Test
        void 명세_기준_값이_설정_파일에서_들어온다() {
            runner.withPropertyValues(API_KEY).run(context -> {
                // when
                CollectorPollProperties poll = context.getBean(CollectorPollProperties.class);
                CollectorRoundProperties round = context.getBean(CollectorRoundProperties.class);
                DartProperties dart = context.getBean(DartProperties.class);

                // then
                assertSoftly(s -> {
                    s.assertThat(poll.peakInterval()).isEqualTo(Duration.ofSeconds(60));
                    s.assertThat(poll.offPeakInterval()).isEqualTo(Duration.ofMinutes(10));
                    s.assertThat(poll.weekendInterval()).isEqualTo(Duration.ofMinutes(30));
                    s.assertThat(poll.peakStart()).isEqualTo(LocalTime.of(7, 0));
                    s.assertThat(poll.peakEnd()).isEqualTo(LocalTime.of(20, 0));
                    s.assertThat(round.roundTimeLimit()).isEqualTo(Duration.ofSeconds(45));
                    s.assertThat(round.sweepInterval()).isEqualTo(Duration.ofMinutes(10));
                    s.assertThat(round.sweepTimeLimit()).isEqualTo(Duration.ofSeconds(120));
                    s.assertThat(dart.retry().maxAttempts()).isEqualTo(4);
                });
            });
        }

        @Test
        @Tag("REQ-BASE-38")
        void 관리자_알림_설정이_설정_파일에서_들어온다() {
            runner.withPropertyValues(API_KEY).run(context -> {
                // when
                TelegramAdminProperties admin = context.getBean(TelegramAdminProperties.class);

                // then
                assertSoftly(s -> {
                    s.assertThat(admin.dedupWindow()).isEqualTo(Duration.ofMinutes(10));
                    s.assertThat(admin.failureCooldown()).isEqualTo(Duration.ofMinutes(1));
                    s.assertThat(admin.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
                    s.assertThat(admin.readTimeout()).isEqualTo(Duration.ofSeconds(3));
                    s.assertThat(admin.retry().maxAttempts()).isEqualTo(2);
                    s.assertThat(admin.retry().interval()).isEqualTo(Duration.ofSeconds(2));
                });
            });
        }

        @Test
        void 인증키_환경변수가_없으면_기동이_실패한다() {
            runner.withPropertyValues("DART_API_KEY=").run(context -> assertThat(context).hasFailed());
        }

        @Test
        void DART_주소가_원격_http면_기동이_실패한다() {
            runner.withPropertyValues(API_KEY, "client.dart.base-url=http://opendart.fss.or.kr")
                    .run(context -> assertThat(context).hasFailed());
        }

        @Test
        void DART_주소가_로컬호스트_http면_기동한다() {
            runner.withPropertyValues(API_KEY, "client.dart.base-url=http://localhost:8089")
                    .run(context -> assertThat(context).hasNotFailed());
        }
    }

    // @Configuration을 붙이지 않는다. 붙이면 ServerApplication의 컴포넌트 스캔(bayes.app.server)이
    // integrationTest 클래스패스에서 이 클래스를 집어 가짜 빈이 실제 컨텍스트에 섞인다
    @ComponentScan("bayes.module.collector")
    @Import({PersistenceConfiguration.class, DartClientConfiguration.class, TelegramClientConfiguration.class,
            ClockConfig.class, LoggingAdminAlert.class})
    static class CollectorWiring {

        @Bean
        NamedParameterJdbcTemplate namedParameterJdbcTemplate() {
            return Mockito.mock(NamedParameterJdbcTemplate.class);
        }

        @Bean
        StringRedisTemplate stringRedisTemplate() {
            return Mockito.mock(StringRedisTemplate.class);
        }

        @Bean
        TransactionOperations transactionOperations() {
            return TransactionOperations.withoutTransaction();
        }

        @Bean
        LockingTaskExecutor lockingTaskExecutor() {
            return Mockito.mock(LockingTaskExecutor.class);
        }
    }
}
