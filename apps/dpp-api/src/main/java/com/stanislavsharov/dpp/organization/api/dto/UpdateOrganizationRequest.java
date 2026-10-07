package com.stanislavsharov.dpp.organization.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateOrganizationRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 100) String slug
) {}
