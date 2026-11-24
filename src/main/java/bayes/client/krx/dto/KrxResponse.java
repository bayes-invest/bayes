package bayes.client.krx.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// 필드명은 추적표 REQ-PRE-06, REQ-DATA-07의 #41 녹화 결과를 따른다
public record KrxResponse<T>(@JsonProperty("OutBlock_1") List<T> rows) {

    public record DailyTrade(
            @JsonProperty("BAS_DD") String basDd,
            @JsonProperty("ISU_CD") String isuCd,
            @JsonProperty("ISU_NM") String isuNm,
            @JsonProperty("MKT_NM") String mktNm,
            @JsonProperty("TDD_CLSPRC") String tddClsprc,
            @JsonProperty("CMPPREVDD_PRC") String cmpprevddPrc,
            @JsonProperty("ACC_TRDVOL") String accTrdvol) {
    }

    public record IssueBase(
            @JsonProperty("ISU_SRT_CD") String isuSrtCd,
            @JsonProperty("ISU_ABBRV") String isuAbbrv,
            @JsonProperty("MKT_TP_NM") String mktTpNm,
            @JsonProperty("LIST_DD") String listDd,
            @JsonProperty("LIST_SHRS") String listShrs) {
    }

    public record IndexDaily(
            @JsonProperty("BAS_DD") String basDd,
            @JsonProperty("IDX_NM") String idxNm,
            @JsonProperty("CLSPRC_IDX") String clsprcIdx) {
    }
}
