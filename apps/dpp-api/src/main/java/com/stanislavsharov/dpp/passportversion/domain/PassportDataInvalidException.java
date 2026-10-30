package com.stanislavsharov.dpp.passportversion.domain;

import com.stanislavsharov.dpp.common.jsonschema.ValidationError;
import java.util.List;

public class PassportDataInvalidException extends RuntimeException {
    private final List<ValidationError> errors;

    public PassportDataInvalidException(List<ValidationError> errors) {
        super("Passport data does not match the selected schema");
        this.errors = List.copyOf(errors);
    }

    public List<ValidationError> getErrors() { return errors; }
}
