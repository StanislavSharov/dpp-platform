package com.stanislavsharov.dpp.productitem.api.dto;

import jakarta.validation.constraints.*;

public record UpdateProductItemRequest(
        @NotBlank @Size(max = 255) String serialNumber
) {}
