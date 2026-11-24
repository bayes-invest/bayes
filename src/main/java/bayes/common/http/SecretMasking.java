package bayes.common.http;

import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

// 요청 로그에 남길 URI와 헤더에서 인증 값을 가린다 (REQ-BASE-53).
// DART 인증키는 쿼리(crtfc_key), 텔레그램 봇 토큰은 경로(/bot{토큰}/), KRX 인증키는 헤더(AUTH_KEY)에 실린다.
// KRX는 쿼리 AUTH_KEY로 보내도 인식해 쿼리도 가린다 (#41)
public final class SecretMasking {

    private static final String MASKED = "****";

    private static final Pattern DART_KEY_QUERY = Pattern.compile("([?&]crtfc_key=)[^&#]*", Pattern.CASE_INSENSITIVE);

    private static final Pattern KRX_KEY_QUERY = Pattern.compile("([?&]auth_key=)[^&#]*", Pattern.CASE_INSENSITIVE);

    // 호스트 바로 뒤가 아니어도(게이트웨이 경로 접두) 토큰 모양(숫자:문자, 인코딩된 %3A 포함)이면 가린다
    private static final Pattern BOT_TOKEN_PATH = Pattern.compile("(/bot)[0-9]+(?::|%3[Aa])[^/?#]+");

    private static final Set<String> SECRET_HEADERS = Set.of("auth_key", "authorization");

    private SecretMasking() {
    }

    public static String maskUri(URI uri) {
        String masked = DART_KEY_QUERY.matcher(uri.toString()).replaceAll("$1" + MASKED);
        masked = KRX_KEY_QUERY.matcher(masked).replaceAll("$1" + MASKED);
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
