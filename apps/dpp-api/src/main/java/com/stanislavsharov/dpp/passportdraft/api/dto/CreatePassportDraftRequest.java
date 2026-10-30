package com.stanislavsharov.dpp.passportdraft.api.dto;

import jakarta.validation.constraints.*;
import java.util.*;

public record CreatePassportDraftRequest(@NotNull UUID schemaVersionId,
                                         @NotBlank @Size(max = 120) String title,
                                         @NotNull Map<String, Object> data) {
    public CreatePassportDraftRequest {
        if (title != null) title = title.trim();
    }
}
