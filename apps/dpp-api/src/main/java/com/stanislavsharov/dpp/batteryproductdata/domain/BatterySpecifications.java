package com.stanislavsharov.dpp.batteryproductdata.domain;

import com.stanislavsharov.dpp.common.domain.DomainValidationException;
import java.math.BigDecimal;

/** Shared invariants for construction, updates and direct service calls. No rounding or trimming. */
public record BatterySpecifications(String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh) {
    public static final int MAX_CHEMISTRY_LENGTH = 255;
    public static final int INTEGER_DIGITS = 13;
    public static final int FRACTION_DIGITS = 6;

    public BatterySpecifications {
        if (chemistry == null || chemistry.isBlank() || chemistry.length() > MAX_CHEMISTRY_LENGTH) {
            throw new DomainValidationException("chemistry", "must contain between 1 and 255 characters");
        }
        requireMeasurement(nominalVoltage, "nominalVoltage");
        requireMeasurement(capacityAh, "capacityAh");
        requireMeasurement(energyWh, "energyWh");
    }

    private static void requireMeasurement(BigDecimal value, String field) {
        if (value == null || value.signum() <= 0 || Math.max(value.scale(), 0) > FRACTION_DIGITS
                || (long) value.precision() - value.scale() > INTEGER_DIGITS) {
            throw new DomainValidationException(field, "must be positive with at most 13 integer and 6 fractional digits");
        }
    }
}
