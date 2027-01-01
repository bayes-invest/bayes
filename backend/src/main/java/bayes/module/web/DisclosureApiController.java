package bayes.module.web;

import bayes.module.web.dto.ApiResponse;
import bayes.module.web.dto.DisclosureDetailResult;
import bayes.module.web.dto.DisclosureDetailView;
import bayes.module.web.dto.DisclosureListView;
import bayes.module.web.service.DisclosureDetailQueryService;
import bayes.module.web.service.DisclosureQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class DisclosureApiController {

    private static final Duration LIST_MAX_AGE = Duration.ofSeconds(30);
    private static final Duration DETAIL_MAX_AGE = Duration.ofMinutes(5);

    private final DisclosureQueryService disclosures;
    private final DisclosureDetailQueryService details;

    private final Clock clock;

    @GetMapping("/api/disclosures")
    public ResponseEntity<ApiResponse<DisclosureListView>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "false") boolean important) {
        LocalDate target = RequestDates.orToday(date, clock);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(LIST_MAX_AGE).cachePublic())
                .body(ApiResponse.of(disclosures.findByDate(target, important), clock));
    }

    @GetMapping("/api/disclosures/{rceptNo:[0-9]{14}}")
    public ResponseEntity<ApiResponse<DisclosureDetailView>> detail(@PathVariable String rceptNo) {
        DisclosureDetailResult result = details.find(rceptNo);

        return ResponseEntity.ok()
                .cacheControl(result.settled()
                        ? CacheControl.maxAge(DETAIL_MAX_AGE).cachePublic()
                        : CacheControl.noStore())
                .body(ApiResponse.of(result.view(), clock));
    }
}
