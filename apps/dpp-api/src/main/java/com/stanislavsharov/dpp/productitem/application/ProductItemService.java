package com.stanislavsharov.dpp.productitem.application;

import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import com.stanislavsharov.dpp.productitem.persistance.ProductItemRepository;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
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
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class ProductItemService {
    private final ProductItemRepository repository;
    private final ProductBatchRepository parents;
    private final NumberCorrectionAuditRepository auditRepository;

    public ProductItemService(ProductItemRepository repository, ProductBatchRepository parents, NumberCorrectionAuditRepository auditRepository) {
        this.repository = repository;
        this.parents = parents;
        this.auditRepository = auditRepository;
    }

    @PreAuthorize("@productItemAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public ProductItem create(UUID organizationId, UUID batchId, String serialNumber) {
        requireId(organizationId, "organizationId");
        requireId(batchId, "batchId");
        validateDetails(serialNumber);
        ProductBatch parent = findParent(organizationId, batchId);
        if (repository.existsByProduct_IdAndSerialNumber(parent.getProduct().getId(), serialNumber)) {
            throw new BusinessException(BusinessError.SERIAL_NUMBER_ALREADY_EXISTS);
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

    @PreAuthorize("@productItemAuth.canCorrectNumber(#organizationId, authentication)")
    @Transactional
    public ProductItem correctNumber(UUID organizationId, UUID id, String newNumber, String reason, Long expectedVersion) {
        NumberCorrection correction = new NumberCorrection(newNumber, reason, expectedVersion);
        ProductItem entity = findRequired(organizationId, id);
        String oldNumber = entity.getSerialNumber();
        correction.checkAgainst(oldNumber, entity.getVersion());
        if (repository.existsByProduct_IdAndSerialNumberAndIdNot(entity.getProduct().getId(), newNumber, id)) {
            throw new BusinessException(BusinessError.SERIAL_NUMBER_ALREADY_EXISTS);
        }
        UUID actorId = UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
        auditRepository.save(new NumberCorrectionAudit(NumberCorrectionAudit.TargetType.PRODUCT_ITEM,
                id, organizationId, entity.getProduct().getId(), actorId, oldNumber, newNumber, reason, entity.getVersion()));
        entity.correctSerialNumber(newNumber);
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
                .orElseThrow(() -> new BusinessException(BusinessError.PRODUCT_ITEM_NOT_FOUND));
    }

    private ProductBatch findParent(UUID organizationId, UUID id) {
        return parents.findByProduct_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new BusinessException(BusinessError.PRODUCT_BATCH_NOT_FOUND));
    }

    private void validateDetails(String serialNumber) {
        if (serialNumber == null || serialNumber.isBlank() || serialNumber.length() > 255) {
            throw new InvalidParameterException("serialNumber must contain between 1 and 255 characters");
        }
    }
}
