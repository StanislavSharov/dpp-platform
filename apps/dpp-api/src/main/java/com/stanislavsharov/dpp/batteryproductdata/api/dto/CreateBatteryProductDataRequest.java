package com.stanislavsharov.dpp.batteryproductdata.api.dto;

import jakarta.validation.constraints.*;
import static com.stanislavsharov.dpp.batteryproductdata.domain.BatterySpecifications.*;
import java.util.UUID;
import java.math.BigDecimal;

public record CreateBatteryProductDataRequest(
        @NotNull UUID organizationId,
        @NotNull UUID productId,
        @NotBlank @Size(max = MAX_CHEMISTRY_LENGTH) String chemistry,
        @NotNull @Positive @Digits(integer = INTEGER_DIGITS, fraction = FRACTION_DIGITS) BigDecimal nominalVoltage,
        @NotNull @Positive @Digits(integer = INTEGER_DIGITS, fraction = FRACTION_DIGITS) BigDecimal capacityAh,
        @NotNull @Positive @Digits(integer = INTEGER_DIGITS, fraction = FRACTION_DIGITS) BigDecimal energyWh
) {}
