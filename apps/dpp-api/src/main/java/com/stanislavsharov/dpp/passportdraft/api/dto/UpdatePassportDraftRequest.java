package com.stanislavsharov.dpp.passportdraft.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.*;
import java.util.Map;

public record UpdatePassportDraftRequest(@NotBlank @Size(max = 120) String title,
                                         @NotNull Map<String, Object> data,
                                         @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL)
                                         @PositiveOrZero long expectedVersion) {
    public UpdatePassportDraftRequest {
        if (title != null) title = title.trim();
    }
}
