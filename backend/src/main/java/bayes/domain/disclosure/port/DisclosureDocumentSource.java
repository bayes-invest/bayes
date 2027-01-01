package bayes.domain.disclosure.port;

public interface DisclosureDocumentSource {

    /** 공시 원문. 받지 못하면 ExternalSourceException으로 던진다. 원문이 없으면 errorCode가 EXTERNAL_NOT_FOUND다. */
    String fetch(String rceptNo);
}
