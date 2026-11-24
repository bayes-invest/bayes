package bayes.common.http;

import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

// 요청 로그에 남길 URI와 헤더에서 인증 값을 가린다 (REQ-BASE-53).
// DART 인증키는 쿼리(crtfc_key), 텔레그램 봇 토큰은 경로(/bot{토큰}/), KIS 키와 접근 토큰은 헤더에 실린다
public final class SecretMasking {

    private static final String MASKED = "****";

    private static final Pattern DART_KEY_QUERY = Pattern.compile("([?&]crtfc_key=)[^&#]*");

    private static final Pattern BOT_TOKEN_PATH = Pattern.compile("(://[^/]+/bot)[^/?#]+");

    private static final Set<String> SECRET_HEADERS = Set.of("appkey", "appsecret", "authorization");

    private SecretMasking() {
    }

    public static String maskUri(URI uri) {
        String masked = DART_KEY_QUERY.matcher(uri.toString()).replaceAll("$1" + MASKED);
        return BOT_TOKEN_PATH.matcher(masked).replaceAll("$1" + MASKED);
    }

    /** 원본은 바꾸지 않고 가린 사본을 돌려준다. */
    public static HttpHeaders maskHeaders(HttpHeaders headers) {
        HttpHeaders masked = new HttpHeaders();
        headers.forEach((name, values) -> masked.addAll(name, isSecret(name) ? List.of(MASKED) : values));
        return masked;
    }

    private static boolean isSecret(String headerName) {
        return SECRET_HEADERS.contains(headerName.toLowerCase(Locale.ROOT));
    }
}
