package com.stanislavsharov.dpp.passportschemaversion.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import java.util.Map;

public record CreatePassportSchemaVersionRequest(
        @NotNull UUID schemaId,
        @NotNull Map<String, Object> definition
) {}
