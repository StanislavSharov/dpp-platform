package com.stanislavsharov.dpp.batteryproductdata.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.batteryproductdata.domain.BatteryProductData;
import com.stanislavsharov.dpp.batteryproductdata.persistence.BatteryProductDataRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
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
        validateDetails(chemistry, nominalVoltage, capacityAh, energyWh);
        Product parent = findParent(organizationId, productId);
        if (!"BATTERY".equals(parent.getCategory().getCode())) {
            throw new InvalidParameterException(
                    "Battery data can only be created for BATTERY products"
            );
        }
        if (repository.existsByProduct_Id(parent.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "BatteryProductData already exists for this product");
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
    public BatteryProductData update(UUID organizationId, UUID id, String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        validateDetails(chemistry, nominalVoltage, capacityAh, energyWh);
        BatteryProductData entity = findRequired(organizationId, id);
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
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "BatteryProductData not found"));
    }

    private Product findParent(UUID organizationId, UUID id) {
        return parents.findByOrganization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private void validateDetails(String chemistry, BigDecimal nominalVoltage, BigDecimal capacityAh, BigDecimal energyWh) {
        if (chemistry == null || chemistry.isBlank() || chemistry.length() > 255) {
            throw new InvalidParameterException("chemistry must contain between 1 and 255 characters");
        }
        if (nominalVoltage == null || nominalVoltage.signum() <= 0 || Math.max(nominalVoltage.scale(), 0) > 6
                || nominalVoltage.precision() - nominalVoltage.scale() > 13) {
            throw new InvalidParameterException("nominalVoltage must be positive with at most 13 integer and 6 fractional digits");
        }
        if (capacityAh == null || capacityAh.signum() <= 0 || Math.max(capacityAh.scale(), 0) > 6
                || capacityAh.precision() - capacityAh.scale() > 13) {
            throw new InvalidParameterException("capacityAh must be positive with at most 13 integer and 6 fractional digits");
        }
        if (energyWh == null || energyWh.signum() <= 0 || Math.max(energyWh.scale(), 0) > 6
                || energyWh.precision() - energyWh.scale() > 13) {
            throw new InvalidParameterException("energyWh must be positive with at most 13 integer and 6 fractional digits");
        }
    }
}
