package com.stanislavsharov.dpp.passportversion.api.dto;

import java.time.Instant;
import java.util.UUID;
import java.util.Map;

public record PassportVersionResponse(
        UUID id, UUID passportId, UUID schemaVersionId, int versionNumber, Map<String, Object> data, Instant createdAt
) {}
