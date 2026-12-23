package bayes.module.web.dto;

import bayes.common.disclaimer.Disclaimer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class ApiResponseTest {

    // KST 2026-12-23 09:12
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-23T00:12:00Z"), ZoneId.of("Asia/Seoul"));

    @Test
    @Tag("REQ-WEB-24")
    void 본문과_만든_시각을_담는다() {
        // when
        ApiResponse<String> response = ApiResponse.of("본문", CLOCK);

        // then
        assertSoftly(s -> {
            s.assertThat(response.data()).isEqualTo("본문");
            s.assertThat(response.meta().asOf()).isEqualTo(OffsetDateTime.parse("2026-12-23T09:12:00+09:00"));
        });
    }

    @Test
    @Tag("REQ-DIS-08")
    void 부르는_쪽이_넣지_않아도_짧은_면책이_들어간다() {
        // when & then
        assertThat(ApiResponse.of("본문", CLOCK).meta().disclaimer()).isEqualTo(Disclaimer.SHORT);
    }
}
