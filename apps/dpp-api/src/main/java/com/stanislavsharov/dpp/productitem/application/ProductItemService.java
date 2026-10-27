package com.stanislavsharov.dpp.productitem.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import com.stanislavsharov.dpp.productitem.persistance.ProductItemRepository;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductItemService {
    private final ProductItemRepository repository;
    private final ProductBatchRepository parents;

    public ProductItemService(ProductItemRepository repository, ProductBatchRepository parents) {
        this.repository = repository;
        this.parents = parents;
    }

    @PreAuthorize("@productItemAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public ProductItem create(UUID organizationId, UUID batchId, String serialNumber) {
        requireId(organizationId, "organizationId");
        requireId(batchId, "batchId");
        validateDetails(serialNumber);
        ProductBatch parent = findParent(organizationId, batchId);
        if (repository.existsByProduct_IdAndSerialNumber(parent.getProduct().getId(), serialNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ProductItem already exists for this product");
        }
        return repository.saveAndFlush(new ProductItem(parent, serialNumber));
    }

    @PreAuthorize("@productItemAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<ProductItem> findAll(UUID organizationId, UUID batchId) {
        requireId(organizationId, "organizationId");
        requireId(batchId, "batchId");
        findParent(organizationId, batchId);
        return repository.findAllByProduct_Organization_IdAndBatch_Id(organizationId, batchId);
    }

    @PreAuthorize("@productItemAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public ProductItem findById(UUID organizationId, UUID id) {
        return findRequired(organizationId, id);
    }

    @PreAuthorize("@productItemAuth.canUpdate(#organizationId, authentication)")
    @Transactional
    public ProductItem update(UUID organizationId, UUID id, String serialNumber) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        validateDetails(serialNumber);
        ProductItem entity = findRequired(organizationId, id);
        if (repository.existsByProduct_IdAndSerialNumberAndIdNot(entity.getProduct().getId(), serialNumber, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Number already exists for this product");
        }
        entity.updateDetails(serialNumber);
        repository.flush();
        return entity;
    }

    @PreAuthorize("@productItemAuth.canDelete(#organizationId, authentication)")
    @Transactional
    public void delete(UUID organizationId, UUID id) {
        repository.delete(findRequired(organizationId, id));
        repository.flush();
    }

    private ProductItem findRequired(UUID organizationId, UUID id) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        return repository.findByProduct_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ProductItem not found"));
    }

    private ProductBatch findParent(UUID organizationId, UUID id) {
        return parents.findByProduct_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ProductBatch not found"));
    }

    private void validateDetails(String serialNumber) {
        if (serialNumber == null || serialNumber.isBlank() || serialNumber.length() > 255) {
            throw new InvalidParameterException("serialNumber must contain between 1 and 255 characters");
        }
    }
}
