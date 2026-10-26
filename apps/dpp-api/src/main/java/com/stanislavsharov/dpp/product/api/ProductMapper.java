package com.stanislavsharov.dpp.product.api;

import com.stanislavsharov.dpp.product.api.dto.ProductResponse;
import com.stanislavsharov.dpp.product.domain.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {
    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getOrganization().getId(),
                product.getCategory().getId(),
                product.getIdentifier(),
                product.getName(),
                product.getDescription(),
                product.getCreatedAt(),
                product.getUpdatedAt(),
                product.getVersion());
    }
}
