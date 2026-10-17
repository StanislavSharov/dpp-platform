package com.stanislavsharov.dpp.membership.persistence;

import com.stanislavsharov.dpp.membership.domain.Membership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository <Membership, UUID> {

}
