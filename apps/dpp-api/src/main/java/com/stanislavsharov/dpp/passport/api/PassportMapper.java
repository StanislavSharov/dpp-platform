package com.stanislavsharov.dpp.passport.api;

import com.stanislavsharov.dpp.passport.api.dto.PassportResponse;
import com.stanislavsharov.dpp.passport.api.dto.PublicPassportResponse;
import com.stanislavsharov.dpp.passport.domain.Passport;
import org.springframework.stereotype.Component;

@Component
public class PassportMapper {
    public PublicPassportResponse toPublicResponse(Passport entity) {
        return new PublicPassportResponse(
                entity.getId(), entity.getProduct().getId(),
                entity.getProduct().getIdentifier(), entity.getProduct().getName(),
                entity.getPublishedSchemaVersion().getId(),
                entity.getPublishedData(), entity.getPublishedAt());
    }

    public PassportResponse toResponse(Passport entity) {
        return new PassportResponse(
                entity.getId(), entity.getProduct().getId(), entity.getStatus(), entity.getCreatedAt(), entity.getUpdatedAt(), entity.getVersion(),
                entity.getPublishedData(), entity.getPublishedSchemaVersion() == null ? null : entity.getPublishedSchemaVersion().getId(),
                entity.getPublishedAt());
    }
}
