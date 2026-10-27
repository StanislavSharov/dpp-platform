package com.stanislavsharov.dpp.batteryproductdata.api.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record UpdateBatteryProductDataRequest(
        @NotBlank @Size(max = 255) String chemistry,
        @NotNull @Positive @Digits(integer = 13, fraction = 6) BigDecimal nominalVoltage,
        @NotNull @Positive @Digits(integer = 13, fraction = 6) BigDecimal capacityAh,
        @NotNull @Positive @Digits(integer = 13, fraction = 6) BigDecimal energyWh
) {}
