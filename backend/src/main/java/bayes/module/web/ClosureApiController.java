package bayes.module.web;

import bayes.module.web.dto.ApiResponse;
import bayes.module.web.dto.ClosureView;
import bayes.module.web.service.ClosureQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class ClosureApiController {

    private static final Duration CLOSURE_MAX_AGE = Duration.ofMinutes(5);

    private final ClosureQueryService closures;

    private final Clock clock;

    /** 휴일 자료가 없으면 data가 null이다. */
    @GetMapping("/api/closures")
    public ResponseEntity<ApiResponse<ClosureView>> closures(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = RequestDates.orToday(date, clock);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(CLOSURE_MAX_AGE).cachePublic())
                .body(ApiResponse.of(closures.findByDate(target).orElse(null), clock));
    }
}
