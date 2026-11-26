package bayes.domain.market.port;

import bayes.domain.market.DailyQuote;

import java.util.List;

public interface DailyPriceRepository {

    /** (종목코드, 거래일)이 같으면 값을 덮어쓴다. 같은 행으로 다시 불러도 결과가 같다. */
    void upsertAll(List<DailyQuote> quotes);

    /** 그 연도의 daily_price 파티션을 만든다. 이미 있으면 아무것도 하지 않는다. */
    void createPartition(int year);
}
