package bayes.domain.disclosure.port;

import bayes.domain.disclosure.Disclosure;

import java.util.Optional;

public interface DisclosureDetailQuery {

    Optional<Disclosure> findByRceptNo(String rceptNo);
}
