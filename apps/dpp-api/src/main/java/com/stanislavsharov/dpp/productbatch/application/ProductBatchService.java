package com.stanislavsharov.dpp.productbatch.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductBatchService {
    private final ProductBatchRepository repository;
    private final ProductRepository parents;

    public ProductBatchService(ProductBatchRepository repository, ProductRepository parents) {
        this.repository = repository;
        this.parents = parents;
    }

    @PreAuthorize("@productBatchAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public ProductBatch create(UUID organizationId, UUID productId, String batchNumber, LocalDate manufacturedAt) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");
        validateDetails(batchNumber, manufacturedAt);
        Product parent = findParent(organizationId, productId);
        if (repository.existsByProduct_IdAndBatchNumber(parent.getId(), batchNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ProductBatch already exists for this product");
        }
        return repository.saveAndFlush(new ProductBatch(parent, batchNumber, manufacturedAt));
    }

    @PreAuthorize("@productBatchAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<ProductBatch> findAll(UUID organizationId, UUID productId) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");
        findParent(organizationId, productId);
        return repository.findAllByProduct_Organization_IdAndProduct_Id(organizationId, productId);
    }

    @PreAuthorize("@productBatchAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public ProductBatch findById(UUID organizationId, UUID id) {
        return findRequired(organizationId, id);
    }

    @PreAuthorize("@productBatchAuth.canUpdate(#organizationId, authentication)")
    @Transactional
    public ProductBatch update(UUID organizationId, UUID id, String batchNumber, LocalDate manufacturedAt) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        validateDetails(batchNumber, manufacturedAt);
        ProductBatch entity = findRequired(organizationId, id);
        if (repository.existsByProduct_IdAndBatchNumberAndIdNot(entity.getProduct().getId(), batchNumber, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Number already exists for this product");
        }
        entity.updateDetails(batchNumber, manufacturedAt);
        repository.flush();
        return entity;
    }

    @PreAuthorize("@productBatchAuth.canDelete(#organizationId, authentication)")
    @Transactional
    public void delete(UUID organizationId, UUID id) {
        repository.delete(findRequired(organizationId, id));
        repository.flush();
    }

    private ProductBatch findRequired(UUID organizationId, UUID id) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        return repository.findByProduct_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ProductBatch not found"));
    }

    private Product findParent(UUID organizationId, UUID id) {
        return parents.findByOrganization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private void validateDetails(String batchNumber, LocalDate manufacturedAt) {
        if (batchNumber == null || batchNumber.isBlank() || batchNumber.length() > 255) {
            throw new InvalidParameterException("batchNumber must contain between 1 and 255 characters");
        }
    }
}
