package com.stanislavsharov.dpp.passport.persistence;

import com.stanislavsharov.dpp.passport.domain.Passport;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PassportRepository extends JpaRepository <Passport, UUID> {
    @EntityGraph(attributePaths = {"product", "publishedSchemaVersion"})
    @Query("select p from Passport p where p.id = :id")
    Optional<Passport> findWithPublishedDetailsById(@Param("id") UUID id);

    Optional<Passport> findByProduct_Organization_IdAndId(UUID organizationId, UUID id);
    Optional<Passport> findByProduct_Organization_IdAndProduct_Id(UUID organizationId, UUID productId);
    List<Passport> findAllByProduct_Organization_Id(UUID organizationId);
    boolean existsByProduct_Id(UUID productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Passport p where p.product.organization.id = :organizationId and p.id = :id")
    Optional<Passport> findByOrganizationIdAndIdForUpdate(@Param("organizationId") UUID organizationId,
                                                       @Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Passport p where p.id = :id")
    Optional<Passport> findByIdForUpdate(@Param("id") UUID id);

}
