package com.stanislavsharov.dpp.product.api.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateProductRequest(
        @NotNull UUID organizationId,
        @NotNull UUID categoryId,
        @NotBlank @Size(max = 100) String identifier,
        @NotBlank @Size(max = 255) String name,
        String description
) {}
