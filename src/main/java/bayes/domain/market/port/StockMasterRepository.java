package bayes.domain.market.port;

import bayes.domain.market.ListedStock;

import java.util.List;

public interface StockMasterRepository {

    /**
     * 그날 상장 종목 전체로 마스터를 맞춘다. 목록의 종목은 listed=true로 upsert하고, 목록에 없는 기존 종목은 listed=false로 둔다. 한 트랜잭션이다. 빈 목록은 받지 않는다(전
     * 종목이 폐지로 바뀌므로).
     */
    void replaceListed(List<ListedStock> stocks);

    /** 목록의 종목만 listed=true로 upsert한다. 목록에 없는 종목은 건드리지 않는다. 빈 목록이면 아무것도 하지 않는다. */
    void upsertListed(List<ListedStock> stocks);
}
