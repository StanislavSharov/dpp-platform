package com.stanislavsharov.dpp.membership.persistence;

import com.stanislavsharov.dpp.membership.domain.Membership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository <Membership, UUID> {
    boolean existsByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    Optional<Membership> findByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    List<Membership> findAllByOrganization_Id(
            UUID organizationId
    );
}
