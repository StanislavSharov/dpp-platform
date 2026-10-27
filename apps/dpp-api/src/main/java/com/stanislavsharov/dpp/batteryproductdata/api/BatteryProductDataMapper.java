package com.stanislavsharov.dpp.batteryproductdata.api;

import com.stanislavsharov.dpp.batteryproductdata.api.dto.BatteryProductDataResponse;
import com.stanislavsharov.dpp.batteryproductdata.domain.BatteryProductData;
import org.springframework.stereotype.Component;

@Component
public class BatteryProductDataMapper {
    public BatteryProductDataResponse toResponse(BatteryProductData value) {
        return new BatteryProductDataResponse(value.getId(), value.getProduct().getId(), value.getChemistry(), value.getNominalVoltage(), value.getCapacityAh(), value.getEnergyWh(), value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
    }
}
