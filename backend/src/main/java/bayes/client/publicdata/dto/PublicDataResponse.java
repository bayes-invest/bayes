package bayes.client.publicdata.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// 필드명은 포털의 V3 명세와 #70 실호출 결과를 따른다. 값은 모두 문자열이다
public record PublicDataResponse<T>(@JsonProperty("response") Envelope<T> envelope) {

    public record Envelope<T>(Header header, Body<T> body) {
    }

    public record Header(String resultCode) {
    }

    public record Body<T>(Integer totalCount, Items<T> items) {
    }

    public record Items<T>(List<T> item) {
    }

    public record StockPrice(
            String basDt,
            String srtnCd,
            String itmsNm,
            String mrktCtg,
            String clpr,
            String vs,
            String trqu,
            String lstgStCnt) {
    }

    public record IndexPrice(String basDt, String idxNm, String clpr) {
    }

    // 특일 정보. locdate는 숫자로 온다 (#81 실호출)
    public record RestDay(Integer locdate, String dateName, String isHoliday) {
    }
}
