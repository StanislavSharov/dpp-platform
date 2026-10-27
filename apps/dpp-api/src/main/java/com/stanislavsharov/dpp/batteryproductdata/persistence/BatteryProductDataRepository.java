package com.stanislavsharov.dpp.batteryproductdata.persistence;

import com.stanislavsharov.dpp.batteryproductdata.domain.BatteryProductData;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BatteryProductDataRepository extends JpaRepository<BatteryProductData, UUID> {
    Optional<BatteryProductData> findByProduct_Organization_IdAndId(UUID organizationId, UUID id);
    List<BatteryProductData> findAllByProduct_Organization_IdAndProduct_Id(UUID organizationId, UUID productId);
    boolean existsByProduct_Id(UUID productId);
}
