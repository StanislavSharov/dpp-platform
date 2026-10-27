package com.stanislavsharov.dpp.productitem.api.dto;

import java.util.UUID;
import java.time.Instant;

public record ProductItemResponse(
        UUID id,
        UUID productId,
        UUID batchId,
        String serialNumber,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
