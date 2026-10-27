package com.stanislavsharov.dpp.common.domain;

import java.util.Map;

public class DomainValidationException extends RuntimeException {
    private final Map<String, String> errors;
    public DomainValidationException(String field, String message) {
        super("Request validation failed");
        errors = Map.of(field, message);
    }
    public Map<String, String> getErrors() { return errors; }
}
