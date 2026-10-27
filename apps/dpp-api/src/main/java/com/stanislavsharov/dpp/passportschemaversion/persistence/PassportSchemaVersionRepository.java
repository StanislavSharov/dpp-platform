package com.stanislavsharov.dpp.passportschemaversion.persistence;

import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

public interface PassportSchemaVersionRepository extends JpaRepository<PassportSchemaVersion, UUID> {
    List<PassportSchemaVersion> findAllBySchema_IdOrderByVersionNumberDesc(UUID schemaId);

    Optional<PassportSchemaVersion> findBySchema_IdAndId(UUID schemaId, UUID id);

    Optional<PassportSchemaVersion> findBySchema_IdAndVersionNumber(UUID schemaId, int versionNumber);

    Optional<PassportSchemaVersion> findFirstBySchema_IdOrderByVersionNumberDesc(UUID schemaId);
}
