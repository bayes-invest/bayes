package bayes.domain.disclosure.port;

import bayes.domain.disclosure.DisclosureTypeRule;

import java.util.List;

public interface DisclosureTypeRepository {

    List<DisclosureTypeRule> findAll();
}
