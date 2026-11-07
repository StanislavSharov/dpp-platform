package com.stanislavsharov.dpp.bulkimport.api.dto;

import java.util.UUID;

public record BulkImportRowResponse(UUID productId, UUID passportId, UUID draftId, long rowNumber) {}
