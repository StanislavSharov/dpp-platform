package com.stanislavsharov.dpp.passportschemaversion.api.dto;

import java.time.Instant;
import java.util.UUID;
import java.util.Map;

public record PassportSchemaVersionResponse(
        UUID id, UUID schemaId, int versionNumber, Map<String, Object> definition, Instant createdAt
) {}
