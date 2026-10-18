package com.stanislavsharov.dpp.membership.api.dto;

import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateMembershipRequest(
        @NotNull UUID userId,
        @NotNull UUID organizationId,
        @NotNull MembershipRole role
) {}