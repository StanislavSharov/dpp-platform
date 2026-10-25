package com.stanislavsharov.dpp.product.persistence;

import com.stanislavsharov.dpp.product.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository <Product, UUID> {

    List<Product> findAllByOrganization_Id(UUID organizationId);

    Optional<Product> findByOrganization_IdAndId(UUID organizationId, UUID productId);

    boolean existsByOrganization_IdAndIdentifier(UUID organizationId, String identifier);


}
