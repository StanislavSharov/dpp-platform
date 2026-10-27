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
import com.stanislavsharov.dpp.common.audit.NumberCorrectionAudit;
import com.stanislavsharov.dpp.common.audit.NumberCorrectionAuditRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductBatchService {
    private final ProductBatchRepository repository;
    private final ProductRepository parents;
    private final NumberCorrectionAuditRepository auditRepository;

    public ProductBatchService(ProductBatchRepository repository, ProductRepository parents, NumberCorrectionAuditRepository auditRepository) {
        this.repository = repository;
        this.parents = parents;
        this.auditRepository = auditRepository;
    }

    @PreAuthorize("@productBatchAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public ProductBatch create(UUID organizationId, UUID productId, String batchNumber, LocalDate manufacturedAt) {
        requireId(organizationId, "organizationId");
        requireId(productId, "productId");
        validateBatchNumber(batchNumber);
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
    public ProductBatch update(UUID organizationId, UUID id, LocalDate manufacturedAt) {
        ProductBatch entity = findRequired(organizationId, id);
        if (entity.getProductionDataFinalizedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Production data is already finalized");
        }
        entity.updateManufacturedAt(manufacturedAt);
        repository.flush();
        return entity;
    }

    @PreAuthorize("@productBatchAuth.canFinalize(#organizationId, authentication)")
    @Transactional
    public ProductBatch finalizeProductionData(UUID organizationId, UUID id, Long expectedVersion) {
        ProductBatch entity = findRequired(organizationId, id);
        checkVersion(entity.getVersion(), expectedVersion);
        if (entity.getProductionDataFinalizedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Production data is already finalized");
        }
        entity.finalizeProductionData(Instant.now());
        repository.flush();
        return entity;
    }

    @PreAuthorize("@productBatchAuth.canCorrectNumber(#organizationId, authentication)")
    @Transactional
    public ProductBatch correctNumber(UUID organizationId, UUID id, String newNumber, String reason, Long expectedVersion) {
        if (newNumber == null || newNumber.isBlank() || newNumber.length() > 255) {
            throw new InvalidParameterException("newNumber must contain between 1 and 255 characters");
        }
        if (reason == null || reason.isBlank() || reason.length() > 1000) {
            throw new InvalidParameterException("reason must contain between 1 and 1000 characters");
        }
        ProductBatch entity = findRequired(organizationId, id);
        checkVersion(entity.getVersion(), expectedVersion);
        String oldNumber = entity.getBatchNumber();
        if (oldNumber.equals(newNumber)) {
            throw new InvalidParameterException("Corrected number must differ from the current number");
        }
        if (repository.existsByProduct_IdAndBatchNumberAndIdNot(entity.getProduct().getId(), newNumber, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Number already exists for this product");
        }
        UUID actorId = UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
        auditRepository.save(new NumberCorrectionAudit(NumberCorrectionAudit.TargetType.PRODUCT_BATCH,
                id, organizationId, entity.getProduct().getId(), actorId, oldNumber, newNumber, reason, entity.getVersion()));
        entity.correctBatchNumber(newNumber);
        repository.flush();
        return entity;
    }

    private void checkVersion(long actualVersion, Long expectedVersion) {
        if (expectedVersion == null || expectedVersion < 0) {
            throw new InvalidParameterException("expectedVersion must be non-negative");
        }
        if (actualVersion != expectedVersion) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Record has changed; reload before continuing");
        }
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

    private void validateBatchNumber(String batchNumber) {
        if (batchNumber == null || batchNumber.isBlank() || batchNumber.length() > 255) {
            throw new InvalidParameterException("batchNumber must contain between 1 and 255 characters");
        }
    }
}
