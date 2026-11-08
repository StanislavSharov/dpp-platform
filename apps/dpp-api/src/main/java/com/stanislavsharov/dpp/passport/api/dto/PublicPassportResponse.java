package com.stanislavsharov.dpp.passport.api.dto;

import java.util.UUID;
import java.util.Map;
import java.time.Instant;

public record PublicPassportResponse(
        UUID id,
        UUID productId,
        String productIdentifier,
        String productName,
        UUID publishedSchemaVersionId,
        Map<String, Object> publishedData,
        Instant publishedAt
) {}
