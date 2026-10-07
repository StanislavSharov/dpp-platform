package com.stanislavsharov.dpp.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

public record ApiError(
        int status,
        String code,
        String message,
        Instant timestamp,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> errors
) {
    public ApiError {
        errors = errors == null ? Map.of() : Map.copyOf(errors);
    }

    public ApiError(int status, String code, String message, Instant timestamp) {
        this(status, code, message, timestamp, Map.of());
    }
}
