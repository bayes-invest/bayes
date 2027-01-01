package bayes.module.classifier.service;

import bayes.domain.disclosure.DisclosureTypeCode;
import bayes.domain.disclosure.ParseResult;

public interface DisclosureDetailParser {

    DisclosureTypeCode type();

    /** 읽지 못하면 예외 대신 uncertain을 돌려준다. */
    ParseResult parse(String document);
}
