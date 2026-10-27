package com.stanislavsharov.dpp.passportschema.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreatePassportSchemaRequest(
        @NotNull UUID categoryId,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 100) String name
) {}
