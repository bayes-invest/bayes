package bayes.client.telegram.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// Bot API 응답 공통 형식. 필드는 공식 문서(core.telegram.org/bots/api#making-requests, #responseparameters)를 따른다
public record TelegramResponse(
        Boolean ok,
        @JsonProperty("error_code") Integer errorCode,
        String description,
        Parameters parameters) {

    public record Parameters(@JsonProperty("retry_after") Integer retryAfter) {
    }
}
