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
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

@BayesIntegrationTest
@ContextConfiguration(classes = ServerApplication.class)
@Import(StoppedPollingConfig.class)
@Tag("REQ-STAT-25")
class RedisTypeStatCacheIntegrationTest {

    private static final String STAT_PATTERN = "stat:*";
    private static final List<String> STAT_KEYS = List.of("stat:v2:RIGHTS_ISSUE:-:KOSDAQ", "stat:v2:RIGHTS_ISSUE:-:ALL",
            "stat:v2:CB_ISSUE:-:KOSPI");
    private static final List<String> OTHER_KEYS = List.of("collector:seen:19990101", "quota:public_data:19990101",
            "alert:dedup:test0000000000000");
    private static final int MANY_KEYS = 2500;
    private static final int CLOSED_PORT = 1;

    private final RedisTypeStatCache cache;
    private final StringRedisTemplate redis;

    RedisTypeStatCacheIntegrationTest(RedisTypeStatCache cache, StringRedisTemplate redis) {
        this.cache = cache;
        this.redis = redis;
    }

    @BeforeEach
    @AfterEach
    void 키를_지운다() {
        Set<String> keys = redis.keys(STAT_PATTERN);
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
        redis.delete(OTHER_KEYS);
    }

    private void 넣는다(List<String> keys) {
        redis.opsForValue().multiSet(keys.stream().collect(Collectors.toMap(Function.identity(), key -> "[]")));
    }

    @Nested
    @DisplayName("Redis가 정상일 때")
    class Available {

        @Test
        void 통계_키를_모두_지우고_다른_접두어의_키는_남긴다() {
            // given
            넣는다(STAT_KEYS);
            넣는다(OTHER_KEYS);

            // when
            cache.evictAll();

            // then
            assertSoftly(s -> {
                s.assertThat(redis.keys(STAT_PATTERN)).isEmpty();
                s.assertThat(redis.countExistingKeys(OTHER_KEYS)).isEqualTo(OTHER_KEYS.size());
            });
        }

        @Test
        void 통계_키가_한_번_훑는_분량보다_많아도_모두_지운다() {
            // given
            넣는다(IntStream.range(0, MANY_KEYS).mapToObj(i -> "stat:v2:RIGHTS_ISSUE:sub" + i + ":ALL").toList());

            // when
            cache.evictAll();

            // then
            assertThat(redis.keys(STAT_PATTERN)).isEmpty();
        }

        @Test
        void 통계_키가_없어도_실패하지_않는다() {
            // when & then
            assertThatCode(cache::evictAll).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Redis에 붙을 수 없을 때 (PLAN-54 D3)")
    class Unavailable {

        @Test
        void 예외를_던진다() {
            // given
            LettuceConnectionFactory factory = new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration("localhost", CLOSED_PORT),
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(1)).build());
            factory.afterPropertiesSet();
            factory.start();
            RedisTypeStatCache down = new RedisTypeStatCache(new StringRedisTemplate(factory));

            // when & then
            assertThatThrownBy(down::evictAll).isInstanceOf(DataAccessException.class);
        }
    }
}
