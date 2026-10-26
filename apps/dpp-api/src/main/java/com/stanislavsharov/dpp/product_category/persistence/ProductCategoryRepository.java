package com.stanislavsharov.dpp.product_category.persistence;

import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductCategoryRepository extends JpaRepository<ProductCategory, UUID> {

    Optional<ProductCategory> findByCode(String code);
    Optional<ProductCategory> findByOrganizationIdAndCategotyId(UUID organizationId, UUID categoryId);
    List<ProductCategory> findAllByOrganizationIdAndCode(UUID organizationId, String code);




}
