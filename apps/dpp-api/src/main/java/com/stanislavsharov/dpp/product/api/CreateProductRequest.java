package com.stanislavsharov.dpp.organization.api.dto;

// Які дані клієнт має право передати при створенні Organization.

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrganizationRequest(@NotBlank @Size(max = 255) String name,@NotBlank @Size(max = 100) String slug){}
