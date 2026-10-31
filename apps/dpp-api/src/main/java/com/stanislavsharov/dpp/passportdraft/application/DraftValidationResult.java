package com.stanislavsharov.dpp.passportdraft.application;

import com.stanislavsharov.dpp.common.jsonschema.ValidationError;
import com.stanislavsharov.dpp.passportdraft.domain.DraftStatus;
import java.util.List;
import java.util.UUID;

public record DraftValidationResult(UUID draftId, boolean valid, List<ValidationError> errors,
                                    DraftStatus draftStatus, long version) {
    public DraftValidationResult {
        errors = List.copyOf(errors);
    }
}
