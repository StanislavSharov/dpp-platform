package com.stanislavsharov.dpp.bulkimport.api;

import com.stanislavsharov.dpp.bulkimport.api.dto.BulkImportJobResponse;
import com.stanislavsharov.dpp.bulkimport.domain.BulkImportJob;
import org.springframework.stereotype.Component;

@Component
public class BulkImportJobMapper {
    public BulkImportJobResponse toResponse(BulkImportJob entity) {
        return new BulkImportJobResponse(entity.getId(), entity.getStatus(), entity.getTotalRows(),
                entity.getProcessedRows(), entity.getErrorCode(), entity.getCreatedAt(),
                entity.getStartedAt(), entity.getCompletedAt());
    }
}
