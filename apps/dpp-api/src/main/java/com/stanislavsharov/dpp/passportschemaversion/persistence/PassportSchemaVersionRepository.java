package com.stanislavsharov.dpp.passportschemaversion.persistence;

import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

public interface PassportSchemaVersionRepository extends JpaRepository<PassportSchemaVersion, UUID> {
    boolean existsBySchema_Id(UUID schemaId);

    @org.springframework.data.jpa.repository.Query("select coalesce(max(v.versionNumber), 0) from PassportSchemaVersion v where v.schema.id = :schemaId")
    int findMaxVersionNumber(@org.springframework.data.repository.query.Param("schemaId") UUID schemaId);

    List<PassportSchemaVersion> findAllBySchema_IdOrderByVersionNumberDesc(UUID schemaId);

    Optional<PassportSchemaVersion> findBySchema_IdAndId(UUID schemaId, UUID id);

    Optional<PassportSchemaVersion> findBySchema_IdAndVersionNumber(UUID schemaId, int versionNumber);

    Optional<PassportSchemaVersion> findFirstBySchema_IdOrderByVersionNumberDesc(UUID schemaId);
}
