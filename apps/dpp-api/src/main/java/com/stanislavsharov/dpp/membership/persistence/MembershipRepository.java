package com.stanislavsharov.dpp.membership.persistence;

import com.stanislavsharov.dpp.membership.domain.Membership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository <Membership, UUID> {
    @Modifying
    @Query("delete from Membership m where m.organization.id = :organizationId")
    void deleteAllByOrganizationId(@Param("organizationId") UUID organizationId);
    boolean existsByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    Optional<Membership> findByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    List<Membership> findAllByUser_Id(UUID userId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "organization"})
    List<Membership> findAllByOrganization_Id(
            UUID organizationId
    );
}
