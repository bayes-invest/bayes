package bayes.app.batch.backfill;

import bayes.domain.disclosure.RawDisclosure;

import java.util.Set;

/** 백필은 종목코드가 남은 Y, K, E를 저장한다. 상장폐지된 회사가 E로 나오기 때문이다 (REQ-COL-36). */
public final class BackfillRowFilter {

    private static final Set<String> STORED_CORP_CLS = Set.of("Y", "K", "E");

    private BackfillRowFilter() {
    }

    public static boolean accepts(RawDisclosure row) {
        return row.corpCls() != null && STORED_CORP_CLS.contains(row.corpCls()) && row.stockCode() != null
                && !row.stockCode().isBlank();
    }
}
