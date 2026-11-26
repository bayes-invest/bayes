package bayes.domain.fixture;

import bayes.domain.disclosure.RawDisclosure;

import java.time.LocalDate;

public final class RawDisclosureFixture {

    private static final LocalDate RCEPT_DT = LocalDate.of(2026, 11, 5);

    private RawDisclosureFixture() {
    }

    public static RawDisclosure 시장구분(String rceptNo, String corpCls) {
        return new RawDisclosure(rceptNo, "00126380", "테스트회사", "005930", corpCls, "주요사항보고서(유상증자결정)", "테스트회사", RCEPT_DT,
                "");
    }

    public static RawDisclosure 보고서명(String reportNm) {
        return new RawDisclosure("20261113000001", "00126380", "테스트회사", "005930", "Y", reportNm, "테스트회사", RCEPT_DT,
                "유");
    }

    public static RawDisclosure 회사_공시(String rceptNo, String corpCode, String reportNm) {
        return new RawDisclosure(rceptNo, corpCode, "테스트회사", "005930", "Y", reportNm, "테스트회사", RCEPT_DT, "");
    }

    public static RawDisclosure 코스피(String rceptNo) {
        return 시장구분(rceptNo, "Y");
    }

    public static RawDisclosure 코스닥(String rceptNo) {
        return 시장구분(rceptNo, "K");
    }

    public static RawDisclosure 코넥스(String rceptNo) {
        return 시장구분(rceptNo, "N");
    }

    public static RawDisclosure 기타법인(String rceptNo) {
        return 시장구분(rceptNo, "E");
    }
}
