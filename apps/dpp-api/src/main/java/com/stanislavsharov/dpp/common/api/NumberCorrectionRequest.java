package com.stanislavsharov.dpp.common.api;

import jakarta.validation.constraints.*;
import static com.stanislavsharov.dpp.common.domain.NumberCorrection.*;

public record NumberCorrectionRequest(
        @NotBlank @Size(max = MAX_NUMBER_LENGTH) String newNumber,
        @NotBlank @Size(max = MAX_REASON_LENGTH) String reason,
        @NotNull @PositiveOrZero Long expectedVersion
) {}
