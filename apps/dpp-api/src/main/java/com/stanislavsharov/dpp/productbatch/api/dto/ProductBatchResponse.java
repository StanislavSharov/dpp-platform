package com.stanislavsharov.dpp.productbatch.api.dto;

import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;

public record ProductBatchResponse(
        UUID id,
        UUID productId,
        String batchNumber,
        LocalDate manufacturedAt,
        Instant productionDataFinalizedAt,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
