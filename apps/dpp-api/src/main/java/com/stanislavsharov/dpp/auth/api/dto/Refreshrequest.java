package com.stanislavsharov.dpp.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record Refreshrequest (@NotBlank @Size(max = 255) String rawToken) {}
