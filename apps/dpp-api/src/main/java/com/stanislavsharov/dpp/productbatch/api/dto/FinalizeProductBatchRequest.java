package com.stanislavsharov.dpp.productbatch.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record FinalizeProductBatchRequest(@NotNull @PositiveOrZero Long expectedVersion) {}
