package bayes.client.dart;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class DartPropertiesTest {

    private static final String API_KEY = "TEST-KEY-NOT-REAL";

    private final DartProperties properties = new DartProperties(
            "https://opendart.fss.or.kr",
            API_KEY,
            Duration.ofSeconds(1),
            Duration.ofSeconds(3),
            new DartProperties.Retry(4, Duration.ofSeconds(2), 2.0));

    @Test
    void 문자열로_바꿔도_인증키가_드러나지_않는다() {
        // when & then
        assertThat(properties.toString()).doesNotContain(API_KEY);
    }

    @Test
    void 문자열에는_인증키를_뺀_설정은_남는다() {
        // when & then
        assertThat(properties.toString()).contains("https://opendart.fss.or.kr").contains("PT3S");
    }
}
