package com.stanislavsharov.dpp.productbatch.api;

import com.stanislavsharov.dpp.productbatch.api.dto.ProductBatchResponse;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import org.springframework.stereotype.Component;

@Component
public class ProductBatchMapper {
    public ProductBatchResponse toResponse(ProductBatch value) {
        return new ProductBatchResponse(value.getId(), value.getProduct().getId(), value.getBatchNumber(), value.getManufacturedAt(), value.getProductionDataFinalizedAt(), value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
    }
}
