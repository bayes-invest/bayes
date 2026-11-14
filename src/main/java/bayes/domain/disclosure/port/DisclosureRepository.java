package bayes.domain.disclosure.port;

import bayes.domain.disclosure.Disclosure;

public interface DisclosureRepository {

    /** 이미 같은 접수번호가 있으면 저장하지 않고 false를 돌려준다. */
    boolean insertIfAbsent(Disclosure disclosure);
}
