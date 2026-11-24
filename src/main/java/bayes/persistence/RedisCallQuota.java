package bayes.persistence;

import bayes.common.error.ExternalSource;
import bayes.domain.market.port.CallQuota;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Redis가 장애면 호출을 막지 않게 true를 돌려준다 (PLAN-44 D5)
@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisCallQuota implements CallQuota {

    private static final String KEY_PREFIX = "quota:";
    private static final String KEY_SEPARATOR = ":";
    private static final Duration KEY_TTL = Duration.ofDays(2);
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;

    private final StringRedisTemplate redis;

    @Override
    public boolean tryAcquire(ExternalSource source, LocalDate day, int dailyLimit) {
        String key = keyOf(source, day);
        try {
            Long count = redis.opsForValue().increment(key);
            if (count == null) {
                return true;
            }
            if (count == 1) {
                redis.expire(key, KEY_TTL);
            }
            return count <= dailyLimit;
        } catch (DataAccessException e) {
            log.warn("call quota unavailable, allowing call source={} cause={}", source, e.getClass().getSimpleName());
            return true;
        }
    }

    private static String keyOf(ExternalSource source, LocalDate day) {
        return KEY_PREFIX + source.name().toLowerCase(Locale.ROOT) + KEY_SEPARATOR + day.format(DAY);
    }
}
