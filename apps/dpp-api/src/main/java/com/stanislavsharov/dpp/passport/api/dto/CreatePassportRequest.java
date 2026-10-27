package com.stanislavsharov.dpp.passport.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreatePassportRequest(
        @NotNull UUID organizationId,
        @NotNull UUID productId
) {}
