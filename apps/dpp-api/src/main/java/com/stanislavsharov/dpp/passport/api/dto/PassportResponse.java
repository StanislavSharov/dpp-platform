package com.stanislavsharov.dpp.passport.api.dto;

import java.time.Instant;
import java.util.UUID;
import java.util.Map;
import com.stanislavsharov.dpp.passport.domain.PassportStatus;

public record PassportResponse(
        UUID id, UUID productId, PassportStatus status, Instant createdAt, Instant updatedAt, long version,
        Map<String, Object> publishedData, UUID publishedSchemaVersionId, Instant publishedAt
) {}
