package com.stanislavsharov.dpp.passportschema.api;

import com.stanislavsharov.dpp.passportschema.api.dto.PassportSchemaResponse;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import org.springframework.stereotype.Component;

@Component
public class PassportSchemaMapper {
    public PassportSchemaResponse toResponse(PassportSchema entity) {
        return new PassportSchemaResponse(
                entity.getId(), entity.getCategory().getId(), entity.getCode(), entity.getName(), entity.getCreatedAt());
    }
}
