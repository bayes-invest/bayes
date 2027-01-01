package bayes.domain.disclosure.port;

public interface DisclosureDocumentSource {

    /** 공시 원문. 아직 올라오지 않았거나 받지 못하면 ExternalSourceException으로 던진다. */
    String fetch(String rceptNo);
}
