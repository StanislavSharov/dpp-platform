package com.stanislavsharov.dpp.product.api.dto;

import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        UUID organizationId,
        UUID categoryId,
        String identifier,
        String name,
        String description,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
