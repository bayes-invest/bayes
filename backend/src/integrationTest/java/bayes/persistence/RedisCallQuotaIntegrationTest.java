package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
import bayes.common.error.ExternalSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-STAT-38")
class RedisCallQuotaIntegrationTest {

    private static final String KEY_PATTERN = "quota:public_data:*";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 25);
    private static final int LIMIT = 3;
    private static final Duration TTL = Duration.ofDays(2);
    private static final int CLOSED_PORT = 1;

    private final RedisCallQuota quota;
    private final StringRedisTemplate redis;

    RedisCallQuotaIntegrationTest(RedisCallQuota quota, StringRedisTemplate redis) {
        this.quota = quota;
        this.redis = redis;
    }

    @BeforeEach
    @AfterEach
    void 호출_수를_지운다() {
        Set<String> keys = redis.keys(KEY_PATTERN);
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    @Nested
    @DisplayName("Redis가 정상일 때")
    class Available {

        @Test
        void 상한까지는_허용하고_상한_다음은_막는다() {
            // when
            boolean first = quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT);
            boolean second = quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT);
            boolean third = quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT);
            boolean fourth = quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT);

            // then
            assertSoftly(s -> {
                s.assertThat(first).isTrue();
                s.assertThat(second).isTrue();
                s.assertThat(third).isTrue();
                s.assertThat(fourth).isFalse();
            });
        }

        @Test
        void 날짜가_바뀌면_다시_센다() {
            // given
            for (int i = 0; i < LIMIT; i++) {
                quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT);
            }

            // when & then
            assertThat(quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY.plusDays(1), LIMIT)).isTrue();
        }

        @Test
        void 날짜_키에는_만료_시간이_있다() {
            // when
            quota.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT);

            // then
            assertThat(redis.getExpire("quota:public_data:20261125")).isBetween(TTL.toSeconds() - 5, TTL.toSeconds());
        }
    }

    @Nested
    @DisplayName("Redis에 붙을 수 없을 때")
    class Unavailable {

        @Test
        void 호출을_막지_않는다() {
            // given
            LettuceConnectionFactory factory = new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration("localhost", CLOSED_PORT),
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(1)).build());
            factory.afterPropertiesSet();
            factory.start();
            RedisCallQuota down = new RedisCallQuota(new StringRedisTemplate(factory));

            // when & then
            assertThat(down.tryAcquire(ExternalSource.PUBLIC_DATA, DAY, LIMIT)).isTrue();
        }
    }
}
