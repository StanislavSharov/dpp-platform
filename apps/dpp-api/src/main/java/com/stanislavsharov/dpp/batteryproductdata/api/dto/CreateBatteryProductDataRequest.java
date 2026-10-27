package com.stanislavsharov.dpp.batteryproductdata.api.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;
import java.math.BigDecimal;

public record CreateBatteryProductDataRequest(
        @NotNull UUID organizationId,
        @NotNull UUID productId,
        @NotBlank @Size(max = 255) String chemistry,
        @NotNull @Positive @Digits(integer = 13, fraction = 6) BigDecimal nominalVoltage,
        @NotNull @Positive @Digits(integer = 13, fraction = 6) BigDecimal capacityAh,
        @NotNull @Positive @Digits(integer = 13, fraction = 6) BigDecimal energyWh
) {}
