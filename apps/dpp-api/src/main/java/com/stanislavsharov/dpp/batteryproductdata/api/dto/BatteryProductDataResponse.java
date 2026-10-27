package com.stanislavsharov.dpp.batteryproductdata.api.dto;

import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;

public record BatteryProductDataResponse(
        UUID id,
        UUID productId,
        String chemistry,
        BigDecimal nominalVoltage,
        BigDecimal capacityAh,
        BigDecimal energyWh,
        Instant createdAt,
        Instant updatedAt,
        long version
) {}
