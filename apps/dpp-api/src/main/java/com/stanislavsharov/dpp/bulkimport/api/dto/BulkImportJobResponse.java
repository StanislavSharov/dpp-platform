package com.stanislavsharov.dpp.bulkimport.api.dto;

import com.stanislavsharov.dpp.bulkimport.domain.BulkImportStatus;

import java.time.Instant;
import java.util.UUID;

public record BulkImportJobResponse(
        UUID id,
        BulkImportStatus status,
        Integer totalRows,
        int processedRows,
        String errorCode,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt
) {}
