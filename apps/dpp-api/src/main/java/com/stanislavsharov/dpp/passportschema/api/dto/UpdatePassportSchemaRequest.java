package com.stanislavsharov.dpp.passportschema.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePassportSchemaRequest(@NotBlank @Size(max = 100) String name) {}
