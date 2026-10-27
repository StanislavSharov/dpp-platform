package com.stanislavsharov.dpp.passportschema.api.dto;

import java.time.Instant;
import java.util.UUID;

public record PassportSchemaResponse(
        UUID id, UUID categoryId, String code, String name, Instant createdAt
) {}
