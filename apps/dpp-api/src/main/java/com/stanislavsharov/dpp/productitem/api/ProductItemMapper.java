package com.stanislavsharov.dpp.productitem.api;

import com.stanislavsharov.dpp.productitem.api.dto.ProductItemResponse;
import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import org.springframework.stereotype.Component;

@Component
public class ProductItemMapper {
    public ProductItemResponse toResponse(ProductItem value) {
        return new ProductItemResponse(value.getId(), value.getProduct().getId(), value.getBatch().getId(), value.getSerialNumber(), value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
    }
}
