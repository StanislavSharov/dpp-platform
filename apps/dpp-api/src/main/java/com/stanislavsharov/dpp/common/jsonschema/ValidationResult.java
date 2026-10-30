package com.stanislavsharov.dpp.common.jsonschema;

import java.util.List;

public record ValidationResult(
        boolean valid,
        List<ValidationError> errors
) {
    public ValidationResult {
        errors = List.copyOf(errors);
    }
}