package bayes.module.web.service;

import bayes.domain.disclosure.port.DisclosureListQuery;
import bayes.module.web.dto.DisclosureListView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class DisclosureQueryService {

    private final DisclosureListQuery disclosures;

    @Transactional(readOnly = true)
    public DisclosureListView findByDate(LocalDate date, boolean importantOnly) {
        return DisclosureListView.of(date, disclosures.findByDate(date, importantOnly));
    }
}
