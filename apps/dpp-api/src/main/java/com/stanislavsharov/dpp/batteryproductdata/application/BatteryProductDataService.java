package com.stanislavsharov.dpp.batteryproductdata.application;

import com.stanislavsharov.dpp.batteryproductdata.domain.BatteryProductData;
import com.stanislavsharov.dpp.batteryproductdata.persistence.BatteryProductDataRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.common.domain.*;
import com.stanislavsharov.dpp.batteryproductdata.domain.BatterySpecifications;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class BatteryProductDataService {
    private final BatteryProductDataRepository repository;
    private final ProductRepository parents;

    public BatteryProductDataService(BatteryProductDataRepository repository, ProductRepository parents) {
        this.repository = repository;
        this.parents = parents;
    }

    @PreAuthorize("@batteryProductDataAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public BatteryProductData create(UUID organizationId, UUID productId, String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");
        new BatterySpecifications(chemistry, nominalVoltage, capacityAh, energyWh);
        Product parent = findParent(organizationId, productId);
        if (!"BATTERY".equals(parent.getCategory().getCode())) {
            throw new BusinessException(BusinessError.BATTERY_PRODUCT_REQUIRED);
        }
        if (repository.existsByProduct_Id(parent.getId())) {
            throw new BusinessException(BusinessError.BATTERY_DATA_ALREADY_EXISTS);
        }
        return repository.saveAndFlush(new BatteryProductData(parent, chemistry, nominalVoltage, capacityAh, energyWh));
    }

    @PreAuthorize("@batteryProductDataAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<BatteryProductData> findAll(UUID organizationId, UUID productId) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");
        findParent(organizationId, productId);
        return repository.findAllByProduct_Organization_IdAndProduct_Id(organizationId, productId);
    }

    @PreAuthorize("@batteryProductDataAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public BatteryProductData findById(UUID organizationId, UUID id) {
        return findRequired(organizationId, id);
    }

    @PreAuthorize("@batteryProductDataAuth.canUpdate(#organizationId, authentication)")
    @Transactional
    public BatteryProductData update(UUID organizationId, UUID id, String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh, Long expectedVersion) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        new BatterySpecifications(chemistry, nominalVoltage, capacityAh, energyWh);
        ExpectedVersion.requireValid(expectedVersion);
        BatteryProductData entity = findRequired(organizationId, id);
        ExpectedVersion.check(entity.getVersion(), expectedVersion);
        entity.updateDetails(chemistry, nominalVoltage, capacityAh, energyWh);
        repository.flush();
        return entity;
    }

    @PreAuthorize("@batteryProductDataAuth.canDelete(#organizationId, authentication)")
    @Transactional
    public void delete(UUID organizationId, UUID id) {
        repository.delete(findRequired(organizationId, id));
        repository.flush();
    }

    private BatteryProductData findRequired(UUID organizationId, UUID id) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        return repository.findByProduct_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new BusinessException(BusinessError.BATTERY_DATA_NOT_FOUND));
    }

    private Product findParent(UUID organizationId, UUID id) {
        return parents.findByOrganization_IdAndId(organizationId, id)
                .orElseThrow(() -> new BusinessException(BusinessError.PRODUCT_NOT_FOUND));
    }

}
