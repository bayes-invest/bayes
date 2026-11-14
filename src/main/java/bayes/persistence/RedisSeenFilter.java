package bayes.persistence;

import bayes.domain.disclosure.port.SeenFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisSeenFilter implements SeenFilter {

    private static final String KEY_PREFIX = "collector:seen:";
    private static final DateTimeFormatter KEY_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Duration TTL = Duration.ofDays(3);

    private final StringRedisTemplate redis;

    @Override
    public Set<String> unseen(LocalDate date, Collection<String> rceptNos) {
        if (rceptNos.isEmpty()) {
            return Set.of();
        }
        try {
            Map<Object, Boolean> rceptNoToSeen = redis.opsForSet().isMember(keyOf(date), rceptNos.toArray());
            if (rceptNoToSeen == null) {
                return Set.copyOf(rceptNos);
            }
            return rceptNos.stream()
                    .filter(rceptNo -> !Boolean.TRUE.equals(rceptNoToSeen.get(rceptNo)))
                    .collect(Collectors.toUnmodifiableSet());
        } catch (DataAccessException e) {
            log.warn("seen filter unavailable, treating all rows as unseen cause={}", e.getClass().getSimpleName());
            return Set.copyOf(rceptNos);
        }
    }

    private static String keyOf(LocalDate date) {
        return KEY_PREFIX + date.format(KEY_DATE);
    }

    @Override
    public void markSeen(LocalDate date, Collection<String> rceptNos) {
        if (rceptNos.isEmpty()) {
            return;
        }
        try {
            String key = keyOf(date);
            redis.opsForSet().add(key, rceptNos.toArray(String[]::new));
            redis.expire(key, TTL);
        } catch (DataAccessException e) {
            log.warn("seen filter unavailable, skipped marking cause={}", e.getClass().getSimpleName());
        }
    }
}
