package bayes.persistence;

import bayes.BayesIntegrationTest;
import bayes.StoppedPollingConfig;
import bayes.app.server.ServerApplication;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.awaitility.Awaitility.await;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-BASE-38")
class RedisAlertThrottleIntegrationTest {

    private static final String KEY_PATTERN = "alert:dedup:*";
    private static final String TITLE = "DART 인증 실패";
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration SHORT_WINDOW = Duration.ofSeconds(1);
    private static final int CLOSED_PORT = 1;

    private final RedisAlertThrottle throttle;
    private final StringRedisTemplate redis;

    RedisAlertThrottleIntegrationTest(RedisAlertThrottle throttle, StringRedisTemplate redis) {
        this.throttle = throttle;
        this.redis = redis;
    }

    @BeforeEach
    @AfterEach
    void 알림_자리를_지운다() {
        Set<String> keys = redis.keys(KEY_PATTERN);
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    @Nested
    @DisplayName("Redis가 정상일 때")
    class Available {

        @Test
        void 처음_보는_제목은_자리를_잡는다() {
            // when & then
            assertThat(throttle.tryAcquire(TITLE, WINDOW)).isTrue();
        }

        @Test
        void 창_안에서_같은_제목은_다시_자리를_잡지_못한다() {
            // given
            throttle.tryAcquire(TITLE, WINDOW);

            // when & then
            assertThat(throttle.tryAcquire(TITLE, WINDOW)).isFalse();
        }

        @Test
        void 다른_제목은_따로_자리를_잡는다() {
            // given
            throttle.tryAcquire(TITLE, WINDOW);

            // when & then
            assertThat(throttle.tryAcquire("DART 호출 한도 초과", WINDOW)).isTrue();
        }

        @Test
        void 자리는_창_길이만큼_유지된다() {
            // when
            throttle.tryAcquire(TITLE, WINDOW);

            // then
            String key = redis.keys(KEY_PATTERN).iterator().next();
            assertThat(redis.getExpire(key)).isBetween(WINDOW.toSeconds() - 1, WINDOW.toSeconds());
        }

        @Test
        void 창이_지나기_전에는_막고_지나면_다시_자리를_잡는다() {
            // given
            throttle.tryAcquire(TITLE, SHORT_WINDOW);

            // when & then
            assertThat(throttle.tryAcquire(TITLE, SHORT_WINDOW)).isFalse();
            await().atMost(Duration.ofSeconds(3)).until(() -> throttle.tryAcquire(TITLE, SHORT_WINDOW));
        }

        @Test
        void 남은_시간을_줄이면_줄인_시간까지만_막는다() {
            // given
            throttle.tryAcquire(TITLE, WINDOW);

            // when
            throttle.holdFor(TITLE, SHORT_WINDOW);

            // then
            assertThat(throttle.tryAcquire(TITLE, WINDOW)).isFalse();
            await().atMost(Duration.ofSeconds(3)).until(() -> throttle.tryAcquire(TITLE, WINDOW));
        }
    }

    @Nested
    @DisplayName("Redis에 붙을 수 없을 때")
    class Unavailable {

        @Test
        void 자리를_잡은_것으로_보고_보내게_한다() {
            // given
            RedisAlertThrottle down = 닫힌_포트의_자리();

            // when & then
            assertThat(down.tryAcquire(TITLE, WINDOW)).isTrue();
        }

        @Test
        void 남은_시간_바꾸기는_예외_없이_넘어간다() {
            // given
            RedisAlertThrottle down = 닫힌_포트의_자리();

            // when & then
            assertThatCode(() -> down.holdFor(TITLE, WINDOW)).doesNotThrowAnyException();
        }

        private RedisAlertThrottle 닫힌_포트의_자리() {
            LettuceConnectionFactory factory = new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration("localhost", CLOSED_PORT),
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(1)).build());
            factory.afterPropertiesSet();
            factory.start();
            return new RedisAlertThrottle(new StringRedisTemplate(factory));
        }
    }
}
