package com.stanislavsharov.dpp.passportversion.api;

import com.stanislavsharov.dpp.passportversion.api.dto.PassportVersionResponse;
import com.stanislavsharov.dpp.passportversion.domain.PassportVersion;
import org.springframework.stereotype.Component;

@Component
public class PassportVersionMapper {
    public PassportVersionResponse toResponse(PassportVersion entity) {
        return new PassportVersionResponse(
                entity.getId(), entity.getPassport().getId(), entity.getSchemaVersion().getId(), entity.getVersionNumber(), entity.getData(), entity.getCreatedAt());
    }
}
