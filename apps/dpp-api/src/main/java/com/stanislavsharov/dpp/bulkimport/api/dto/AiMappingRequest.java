package com.stanislavsharov.dpp.bulkimport.api.dto;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AiMappingRequest(
        @NotNull UUID organizationId,
        @NotNull UUID categoryId,
        @NotNull UUID schemaVersionId,
        @NotEmpty @Size(max = 100)
        Map<@NotBlank String, @NotNull @Size(max = 10) List<@NotNull String>> columns
) {}
