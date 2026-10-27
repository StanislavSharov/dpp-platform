package com.stanislavsharov.dpp.passportversion.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import java.util.Map;

public record CreatePassportVersionRequest(
        @NotNull UUID organizationId,
        @NotNull UUID passportId,
        @NotNull UUID schemaVersionId,
        @NotNull Map<String, Object> data
) {}
