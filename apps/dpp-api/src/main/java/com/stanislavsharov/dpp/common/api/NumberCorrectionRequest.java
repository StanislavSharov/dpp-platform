package com.stanislavsharov.dpp.common.api;

import jakarta.validation.constraints.*;

public record NumberCorrectionRequest(
        @NotBlank @Size(max = 255) String newNumber,
        @NotBlank @Size(max = 1000) String reason,
        @NotNull @PositiveOrZero Long expectedVersion
) {}
