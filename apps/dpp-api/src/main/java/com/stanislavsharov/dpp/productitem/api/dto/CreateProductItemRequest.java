package com.stanislavsharov.dpp.productitem.api.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record CreateProductItemRequest(
        @NotNull UUID organizationId,
        @NotNull UUID batchId,
        @NotBlank @Size(max = 255) String serialNumber
) {}
