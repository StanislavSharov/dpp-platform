package com.stanislavsharov.dpp.product_category.persistence;

import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProductCategoryRepository extends JpaRepository<ProductCategory, UUID> {
    Optional<ProductCategory> findByCode(String code);

    @Query("select (count(p) > 0) from Product p where p.category.id = :categoryId")
    boolean isUsedByProducts(@Param("categoryId") UUID categoryId);
}
