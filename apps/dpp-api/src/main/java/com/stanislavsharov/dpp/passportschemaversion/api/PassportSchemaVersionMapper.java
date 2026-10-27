package com.stanislavsharov.dpp.passportschemaversion.api;

import com.stanislavsharov.dpp.passportschemaversion.api.dto.PassportSchemaVersionResponse;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import org.springframework.stereotype.Component;

@Component
public class PassportSchemaVersionMapper {
    public PassportSchemaVersionResponse toResponse(PassportSchemaVersion entity) {
        return new PassportSchemaVersionResponse(
                entity.getId(), entity.getSchema().getId(), entity.getVersionNumber(), entity.getDefinition(), entity.getCreatedAt());
    }
}
