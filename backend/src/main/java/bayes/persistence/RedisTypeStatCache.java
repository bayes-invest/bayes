package bayes.persistence;

import bayes.domain.stats.port.TypeStatCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

// Redis 예외를 삼키지 않는다. 무효화가 실패하면 통계 스텝이 실패한다 (PLAN-54 D3)
@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisTypeStatCache implements TypeStatCache {

    private static final String KEY_PATTERN = CachedTypeStatQuery.KEY_PREFIX + "*";
    private static final long SCAN_COUNT = 1000;

    private final StringRedisTemplate redis;

    @Override
    public void evictAll() {
        List<String> keys = new ArrayList<>();
        try (Cursor<String> cursor = redis
                .scan(ScanOptions.scanOptions().match(KEY_PATTERN).count(SCAN_COUNT).build())) {
            cursor.forEachRemaining(keys::add);
        }

        if (!keys.isEmpty()) {
            redis.unlink(keys);
        }
        log.info("type stat cache evicted keys={}", keys.size());
    }
}
