package com.stanislavsharov.dpp.productbatch.api.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;
import java.time.LocalDate;

public record CreateProductBatchRequest(
        @NotNull UUID organizationId,
        @NotNull UUID productId,
        @NotBlank @Size(max = 255) String batchNumber,
        LocalDate manufacturedAt
) {}
