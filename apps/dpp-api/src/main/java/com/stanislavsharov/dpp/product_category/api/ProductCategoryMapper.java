package com.stanislavsharov.dpp.product_category.api;

import com.stanislavsharov.dpp.product_category.api.dto.ProductCategoryResponse;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import org.springframework.stereotype.Component;

@Component
public class ProductCategoryMapper {
    public ProductCategoryResponse toResponse(ProductCategory category) {
        return new ProductCategoryResponse(
                category.getId(),
                category.getCode(),
                category.getName(),
                category.isActive(),
                category.getCreatedAt());
    }
}
