package com.stanislavsharov.dpp.productbatch.persistence;

import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductBatchRepository extends JpaRepository<ProductBatch, UUID> {
    Optional<ProductBatch> findByProduct_Organization_IdAndId(UUID organizationId, UUID id);
    List<ProductBatch> findAllByProduct_Organization_IdAndProduct_Id(UUID organizationId, UUID productId);
    boolean existsByProduct_IdAndBatchNumber(UUID productId, String number);
    boolean existsByProduct_IdAndBatchNumberAndIdNot(UUID productId, String number, UUID id);
}
