package bayes.domain.market;

import java.util.List;

/** 형식 오류로 건너뛴 행은 rows에 없고 그 종목코드가 skippedCodes에 있다. */
public record FetchResult<T>(List<T> rows, List<String> skippedCodes) {

    public FetchResult {
        rows = List.copyOf(rows);
        skippedCodes = List.copyOf(skippedCodes);
    }

    public static <T> FetchResult<T> empty() {
        return new FetchResult<>(List.of(), List.of());
    }
}
