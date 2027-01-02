package bayes.module.web;

import bayes.module.web.dto.ApiResponse;
import bayes.module.web.dto.StatListView;
import bayes.module.web.service.StatQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;

@RestController
@RequiredArgsConstructor
public class StatApiController {

    private static final Duration STATS_MAX_AGE = Duration.ofHours(1);

    private final StatQueryService stats;

    private final Clock clock;

    @GetMapping("/api/stats")
    public ResponseEntity<ApiResponse<StatListView>> stats() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(STATS_MAX_AGE).cachePublic())
                .body(ApiResponse.of(stats.findAll(), clock));
    }
}
