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
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-COL-10")
class RedisSeenFilterIntegrationTest {

    private static final LocalDate DATE = LocalDate.of(2026, 11, 16);
    private static final String KEY = "collector:seen:20261116";
    private static final int CLOSED_PORT = 1;

    private final RedisSeenFilter seenFilter;
    private final StringRedisTemplate redis;

    RedisSeenFilterIntegrationTest(RedisSeenFilter seenFilter, StringRedisTemplate redis) {
        this.seenFilter = seenFilter;
        this.redis = redis;
    }

    @BeforeEach
    @AfterEach
    void 본_것_집합을_지운다() {
        redis.delete(KEY);
    }

    @Nested
    @DisplayName("Redis가 정상일 때")
    class Available {

        @Test
        void 표시하기_전에는_전부_처음_본_것이다() {
            // when & then
            assertThat(seenFilter.unseen(DATE, List.of("A", "B"))).containsExactlyInAnyOrder("A", "B");
        }

        @Test
        void 표시한_접수번호는_다음_판정에서_빠진다() {
            // given
            seenFilter.markSeen(DATE, List.of("A"));

            // when & then
            assertThat(seenFilter.unseen(DATE, List.of("A", "B"))).containsExactly("B");
        }

        @Test
        void 날짜별_키에_TTL_3일로_표시한다() {
            // when
            seenFilter.markSeen(DATE, List.of("A"));

            // then
            Long ttlSeconds = redis.getExpire(KEY, TimeUnit.SECONDS);
            assertThat(redis.opsForSet().isMember(KEY, "A")).isTrue();
            assertThat(ttlSeconds).isBetween(Duration.ofDays(3).minusMinutes(1).toSeconds(),
                    Duration.ofDays(3).toSeconds());
        }

        @Test
        void 다른_날짜의_표시는_섞이지_않는다() {
            // given
            seenFilter.markSeen(DATE, List.of("A"));

            // when & then
            assertThat(seenFilter.unseen(DATE.plusDays(1), List.of("A"))).containsExactly("A");
        }
    }

    @Nested
    @DisplayName("Redis에 붙을 수 없을 때")
    @Tag("REQ-COL-11")
    class Unavailable {

        private LocalDate date = DATE;

        @Test
        void 판정은_전부_처음_본_것으로_돌려준다() {
            // given
            RedisSeenFilter down = 닫힌_포트의_필터();

            // when & then
            assertThat(down.unseen(date, List.of("A", "B"))).containsExactlyInAnyOrder("A", "B");
        }

        @Test
        void 표시는_예외_없이_넘어간다() {
            // given
            RedisSeenFilter down = 닫힌_포트의_필터();

            // when & then
            assertThatCode(() -> down.markSeen(date, List.of("A"))).doesNotThrowAnyException();
        }

        private RedisSeenFilter 닫힌_포트의_필터() {
            LettuceConnectionFactory factory = new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration("localhost", CLOSED_PORT),
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(1)).build());
            factory.afterPropertiesSet();
            factory.start();
            return new RedisSeenFilter(new StringRedisTemplate(factory));
        }
    }
}
