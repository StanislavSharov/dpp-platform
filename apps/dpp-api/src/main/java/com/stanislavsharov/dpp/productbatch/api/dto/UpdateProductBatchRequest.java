package com.stanislavsharov.dpp.productbatch.api.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record UpdateProductBatchRequest(
        @NotBlank @Size(max = 255) String batchNumber,
        LocalDate manufacturedAt
) {}
