package bayes.module.classifier.fixture;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public final class DisclosureDocumentFixture {

    private static final Charset CP949 = Charset.forName("MS949");

    private DisclosureDocumentFixture() {
    }

    public static String 원문(String fileName) {
        byte[] bytes;
        try {
            bytes = new ClassPathResource("dart/document/" + fileName).getContentAsByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, CP949);
        }
    }

    /** 원문의 한 곳을 바꾼다. 바꿀 곳이 없으면 테스트가 조용히 통과하지 않게 실패한다. */
    public static String 바꾼_원문(String fileName, String from, String to) {
        String document = 원문(fileName);
        if (!document.contains(from)) {
            throw new IllegalArgumentException(fileName + "에 없는 문구: " + from);
        }
        return document.replace(from, to);
    }
}
