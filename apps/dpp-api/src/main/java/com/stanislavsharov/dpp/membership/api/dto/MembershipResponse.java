package com.stanislavsharov.dpp.membership.api.dto;

import com.stanislavsharov.dpp.membership.domain.MembershipRole;

import java.time.Instant;
import java.util.UUID;


public record MembershipResponse (UUID id , UUID userId, UUID organizationId, MembershipRole role, Instant createdAt, Instant updatedAt, String email, long version){}
