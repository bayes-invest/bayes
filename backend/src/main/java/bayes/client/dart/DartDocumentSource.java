package bayes.client.dart;

import bayes.common.error.ExternalSourceException;
import bayes.domain.disclosure.port.DisclosureDocumentSource;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;

import static bayes.common.error.ErrorCode.EXTERNAL_BAD_RESPONSE;
import static bayes.common.error.ErrorCode.EXTERNAL_NOT_FOUND;
import static bayes.common.error.ErrorCode.EXTERNAL_RATE_LIMITED;
import static bayes.common.error.ErrorCode.EXTERNAL_UNAVAILABLE;

@RequiredArgsConstructor
public class DartDocumentSource implements DisclosureDocumentSource {

    private static final String DOCUMENT_PATH = "/api/document.xml";
    private static final String PARAM_API_KEY = "crtfc_key";
    private static final String PARAM_RCEPT_NO = "rcept_no";

    private static final Pattern ERROR_STATUS = Pattern.compile("<status>([0-9]{3})</status>");
    // 목록에 갓 나온 공시는 원문이 아직 없을 수 있다. 바로가 아니라 복구 경로가 다시 부른다 (PLAN-87)
    private static final Set<String> NOT_READY_STATUSES = Set.of("013", "014");
    private static final Charset CP949 = Charset.forName("MS949");

    private static final byte[] ZIP_SIGNATURE = {'P', 'K'};
    private static final String DETAIL_EMPTY_BODY = "empty body";
    private static final String DETAIL_NOT_ZIP = "not zip";
    private static final String DETAIL_BROKEN_ZIP = "broken zip";
    private static final String DETAIL_TOO_LARGE = "document too large";
    private static final String DETAIL_RATE_LIMITER = "rate limiter";

    private final RestClient restClient;
    private final Retry retry;
    private final RateLimiter rateLimiter;

    private final DartProperties properties;
    private final DartDocumentProperties documentProperties;

    @Override
    public String fetch(String rceptNo) {
        return decode(unzip(retry.executeSupplier(() -> attempt(rceptNo))));
    }

    private byte[] attempt(String rceptNo) {
        try {
            return rateLimiter.executeSupplier(() -> request(rceptNo));
        } catch (RequestNotPermitted e) {
            // 이미 timeout만큼 기다렸다. 여기서 다시 부르지 않고 복구 경로에 맡긴다
            throw DartFailures.transport(EXTERNAL_RATE_LIMITED, false, DETAIL_RATE_LIMITER);
        }
    }

    private byte[] request(String rceptNo) {
        try {
            byte[] body = restClient.get()
                    .uri(uri -> uri.path(DOCUMENT_PATH)
                            .queryParam(PARAM_API_KEY, properties.apiKey())
                            .queryParam(PARAM_RCEPT_NO, rceptNo)
                            .build())
                    .retrieve()
                    .body(byte[].class);
            return requireZip(body);
        } catch (RestClientResponseException e) {
            throw DartFailures.http(e);
        } catch (ResourceAccessException e) {
            throw DartFailures.transport(EXTERNAL_UNAVAILABLE, true, e.getClass().getSimpleName());
        } catch (RestClientException e) {
            throw DartFailures.body(e);
        }
    }

    // 오류는 ZIP 대신 status가 든 XML로 온다
    private static byte[] requireZip(byte[] body) {
        if (body == null || body.length == 0) {
            throw DartFailures.transport(EXTERNAL_BAD_RESPONSE, false, DETAIL_EMPTY_BODY);
        }
        if (body.length >= ZIP_SIGNATURE.length && body[0] == ZIP_SIGNATURE[0] && body[1] == ZIP_SIGNATURE[1]) {
            return body;
        }
        Matcher status = ERROR_STATUS.matcher(new String(body, StandardCharsets.UTF_8));
        if (!status.find()) {
            throw DartFailures.transport(EXTERNAL_BAD_RESPONSE, false, DETAIL_NOT_ZIP);
        }
        throw statusFailure(status.group(1));
    }

    private static ExternalSourceException statusFailure(String status) {
        return NOT_READY_STATUSES.contains(status)
                ? DartFailures.status(EXTERNAL_NOT_FOUND, true, status)
                : DartFailures.status(status);
    }

    private byte[] unzip(byte[] body) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(body))) {
            if (zip.getNextEntry() == null) {
                throw DartFailures.transport(EXTERNAL_BAD_RESPONSE, false, DETAIL_BROKEN_ZIP);
            }
            byte[] document = zip.readNBytes(documentProperties.maxBytes() + 1);
            if (document.length > documentProperties.maxBytes()) {
                throw DartFailures.transport(EXTERNAL_BAD_RESPONSE, false, DETAIL_TOO_LARGE);
            }
            return document;
        } catch (IOException e) {
            throw DartFailures.transport(EXTERNAL_BAD_RESPONSE, false, DETAIL_BROKEN_ZIP);
        }
    }

    // 문서에 적힌 인코딩과 실제가 다르다. 실제 바이트로 판단한다 (research/dart/RESULT.md)
    private static String decode(byte[] document) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(document)).toString();
        } catch (CharacterCodingException e) {
            return new String(document, CP949);
        }
    }
}
