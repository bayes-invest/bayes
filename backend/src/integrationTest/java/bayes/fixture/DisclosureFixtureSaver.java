package bayes.fixture;

import bayes.domain.disclosure.Disclosure;
import bayes.domain.disclosure.port.DisclosureRepository;
import org.springframework.boot.test.context.TestComponent;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static bayes.domain.fixture.RawDisclosureFixture.회사_공시;

@TestComponent
public class DisclosureFixtureSaver {

    public static final String CORP_CODE = "00126380";
    public static final String OTHER_CORP_CODE = "00164779";

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-16T01:23:45Z"), ZoneId.of("Asia/Seoul"));

    private final DisclosureRepository repository;

    public DisclosureFixtureSaver(DisclosureRepository repository) {
        this.repository = repository;
    }

    public Disclosure 수집(String rceptNo, String reportNm) {
        return 수집(rceptNo, CORP_CODE, reportNm);
    }

    public Disclosure 수집(String rceptNo, String corpCode, String reportNm) {
        Disclosure disclosure = Disclosure.collect(회사_공시(rceptNo, corpCode, reportNm), CLOCK);
        repository.insertIfAbsent(disclosure);
        return disclosure;
    }

    public Disclosure 백필(String rceptNo, String reportNm) {
        Disclosure disclosure = Disclosure.backfill(회사_공시(rceptNo, CORP_CODE, reportNm), CLOCK);
        repository.insertIfAbsent(disclosure);
        return disclosure;
    }
}
