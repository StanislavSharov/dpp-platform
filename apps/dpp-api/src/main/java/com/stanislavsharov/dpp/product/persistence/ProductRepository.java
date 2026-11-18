package com.stanislavsharov.dpp.product.persistence;

import com.stanislavsharov.dpp.product.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository <Product, UUID> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Product p where p.organization.id = :organizationId and p.id = :id")
    Optional<Product> findByOrganizationIdAndIdForUpdate(
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId,
            @org.springframework.data.repository.query.Param("id") UUID id);

    List<Product> findAllByOrganization_Id(UUID organizationId);

    Optional<Product> findByOrganization_IdAndId(UUID organizationId, UUID productId);

    boolean existsByOrganization_IdAndIdentifier(UUID organizationId, String identifier);
    boolean existsByOrganization_Id(UUID organizationId);


}
