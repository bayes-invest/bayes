package bayes.persistence;

import bayes.domain.notify.port.AlertThrottle;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

// Redis가 장애면 그냥 보내게 true를 돌려준다 (PLAN-34 D3)
@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisAlertThrottle implements AlertThrottle {

    private static final String KEY_PREFIX = "alert:dedup:";
    private static final String HASH_ALGORITHM = "SHA-256";
    private static final int KEY_HASH_LENGTH = 16;
    private static final String MARK = "1";

    private final StringRedisTemplate redis;

    @Override
    public boolean tryAcquire(String title, Duration window) {
        try {
            Boolean acquired = redis.opsForValue().setIfAbsent(keyOf(title), MARK, window);
            return !Boolean.FALSE.equals(acquired);
        } catch (DataAccessException e) {
            log.warn("alert throttle unavailable, sending anyway cause={}", e.getClass().getSimpleName());
            return true;
        }
    }

    private static String keyOf(String title) {
        try {
            byte[] digest = MessageDigest.getInstance(HASH_ALGORITHM).digest(title.getBytes(StandardCharsets.UTF_8));
            return KEY_PREFIX + HexFormat.of().formatHex(digest).substring(0, KEY_HASH_LENGTH);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(HASH_ALGORITHM, e);
        }
    }

    @Override
    public void holdFor(String title, Duration duration) {
        try {
            redis.opsForValue().set(keyOf(title), MARK, duration);
        } catch (DataAccessException e) {
            log.warn("alert throttle unavailable, skipped hold cause={}", e.getClass().getSimpleName());
        }
    }
}
