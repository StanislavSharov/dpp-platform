package com.stanislavsharov.dpp.productbatch.api.dto;

import com.stanislavsharov.dpp.common.api.StrictRequest;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;

public record UpdateProductBatchRequest(LocalDate manufacturedAt,
                                       @NotNull @PositiveOrZero Long expectedVersion) implements StrictRequest {}
