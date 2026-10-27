package com.stanislavsharov.dpp.productitem.persistance;

import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductItemRepository extends JpaRepository<ProductItem, UUID> {
    Optional<ProductItem> findByProduct_Organization_IdAndId(UUID organizationId, UUID id);
    List<ProductItem> findAllByProduct_Organization_IdAndBatch_Id(UUID organizationId, UUID batchId);
    boolean existsByProduct_IdAndSerialNumber(UUID productId, String number);
    boolean existsByProduct_IdAndSerialNumberAndIdNot(UUID productId, String number, UUID id);
}
