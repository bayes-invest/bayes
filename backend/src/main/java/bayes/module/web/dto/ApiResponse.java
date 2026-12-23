package bayes.module.web.dto;

import bayes.common.disclaimer.Disclaimer;

import java.time.Clock;
import java.time.OffsetDateTime;

public record ApiResponse<T>(T data, Meta meta) {

    public record Meta(OffsetDateTime asOf, String disclaimer) {
    }

    public static <T> ApiResponse<T> of(T data, Clock clock) {
        return new ApiResponse<>(data, new Meta(OffsetDateTime.now(clock), Disclaimer.SHORT));
    }
}
