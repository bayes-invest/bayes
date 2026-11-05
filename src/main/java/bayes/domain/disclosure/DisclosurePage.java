package bayes.domain.disclosure;

import java.util.List;

public record DisclosurePage(int pageNo, int totalPage, List<RawDisclosure> rows) {
}
