package com.stanislavsharov.dpp.product_category.api.dto;

import java.time.Instant;
import java.util.UUID;

public record ProductCategoryResponse(
        UUID id,
        String code,
        String name,
        boolean active,
        Instant createdAt
) {}
