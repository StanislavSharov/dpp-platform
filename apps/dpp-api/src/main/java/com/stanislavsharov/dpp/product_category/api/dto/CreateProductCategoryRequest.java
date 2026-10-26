package com.stanislavsharov.dpp.product_category.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProductCategoryRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 100) String name
) {}
