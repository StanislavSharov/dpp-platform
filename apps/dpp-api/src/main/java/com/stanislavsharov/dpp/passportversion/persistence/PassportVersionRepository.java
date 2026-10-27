package com.stanislavsharov.dpp.passportversion.persistence;

import com.stanislavsharov.dpp.passportversion.domain.PassportVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

public interface PassportVersionRepository extends JpaRepository<PassportVersion, UUID> {
    boolean existsByPassport_Id(UUID passportId);

    Optional<PassportVersion> findByPassport_Product_Organization_IdAndId(UUID organizationId, UUID id);

    List<PassportVersion> findAllByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(
            UUID organizationId, UUID passportId);

    Optional<PassportVersion> findByPassport_Product_Organization_IdAndPassport_IdAndId(
            UUID organizationId, UUID passportId, UUID id);

    Optional<PassportVersion> findByPassport_Product_Organization_IdAndPassport_IdAndVersionNumber(
            UUID organizationId, UUID passportId, int versionNumber);

    Optional<PassportVersion> findFirstByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(
            UUID organizationId, UUID passportId);
}
