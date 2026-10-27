package com.stanislavsharov.dpp.productbatch.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.common.domain.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
            throw new BusinessException(BusinessError.BATCH_NUMBER_ALREADY_EXISTS);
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
    public ProductBatch update(UUID organizationId, UUID id, LocalDate manufacturedAt, Long expectedVersion) {
        ExpectedVersion.requireValid(expectedVersion);
        ProductBatch entity = findRequired(organizationId, id);
        ExpectedVersion.check(entity.getVersion(), expectedVersion);
        entity.updateManufacturedAt(manufacturedAt);
        repository.flush();
        return entity;
    }

    @PreAuthorize("@productBatchAuth.canFinalize(#organizationId, authentication)")
    @Transactional
    public ProductBatch finalizeProductionData(UUID organizationId, UUID id, Long expectedVersion) {
        ProductBatch entity = findRequired(organizationId, id);
        ExpectedVersion.check(entity.getVersion(), expectedVersion);
        entity.finalizeProductionData(Instant.now());
        repository.flush();
        return entity;
    }

    @PreAuthorize("@productBatchAuth.canCorrectNumber(#organizationId, authentication)")
    @Transactional
    public ProductBatch correctNumber(UUID organizationId, UUID id, String newNumber, String reason, Long expectedVersion) {
        NumberCorrection correction = new NumberCorrection(newNumber, reason, expectedVersion);
        ProductBatch entity = findRequired(organizationId, id);
        String oldNumber = entity.getBatchNumber();
        correction.checkAgainst(oldNumber, entity.getVersion());
        if (repository.existsByProduct_IdAndBatchNumberAndIdNot(entity.getProduct().getId(), newNumber, id)) {
            throw new BusinessException(BusinessError.BATCH_NUMBER_ALREADY_EXISTS);
        }
        UUID actorId = UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
        auditRepository.save(new NumberCorrectionAudit(NumberCorrectionAudit.TargetType.PRODUCT_BATCH,
                id, organizationId, entity.getProduct().getId(), actorId, oldNumber, newNumber, reason, entity.getVersion()));
        entity.correctBatchNumber(newNumber);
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
                .orElseThrow(() -> new BusinessException(BusinessError.PRODUCT_BATCH_NOT_FOUND));
    }

    private Product findParent(UUID organizationId, UUID id) {
        return parents.findByOrganization_IdAndId(organizationId, id)
                .orElseThrow(() -> new BusinessException(BusinessError.PRODUCT_NOT_FOUND));
    }

    private void validateBatchNumber(String batchNumber) {
        if (batchNumber == null || batchNumber.isBlank() || batchNumber.length() > 255) {
            throw new InvalidParameterException("batchNumber must contain between 1 and 255 characters");
        }
    }
}
