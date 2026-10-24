package com.stanislavsharov.dpp.membership.application;


import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.net.PortUnreachableException;
import java.util.Optional;
import java.util.UUID;

@Service("memAuth")
public class MembershipAuthorizationService {
    private final MembershipRepository membershipRepository;

    public MembershipAuthorizationService (MembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;

    }

    public boolean canAddMember(Authentication authentication, UUID organizationId, MembershipRole targetRole) {

        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken
                || authentication.getName() == null || organizationId == null || targetRole == null) {
            return false;
        }

        UUID userId;
        try {
            userId = UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException exception) {
            return false;
        }
        Optional<Membership> membershipOptional = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId);

        if(membershipOptional.isEmpty()){
            return false;
        }

        Membership membership = membershipOptional.get();

        if (membership.getRole() == MembershipRole.OWNER) {
            return targetRole == MembershipRole.ADMIN
                    || targetRole == MembershipRole.EDITOR
                    || targetRole == MembershipRole.VIEWER;
        }
        if (membership.getRole() == MembershipRole.ADMIN) {
            return targetRole == MembershipRole.EDITOR || targetRole == MembershipRole.VIEWER;
        }
        return false;
    }

    public boolean canReadOrganization(Authentication authentication, UUID organizationId) {
        return authenticatedUserId(authentication)
                .filter(userId -> organizationId != null)
                .map(userId -> hasReadPermission(userId, organizationId))
                .orElse(false);
    }

    public boolean canReadMembership(Authentication authentication, UUID membershipId) {
        Optional<UUID> userId = authenticatedUserId(authentication);
        if (userId.isEmpty() || membershipId == null) {
            return false;
        }
        return membershipRepository.findById(membershipId)
                .map(membership -> hasReadPermission(
                        userId.get(), membership.getOrganization().getId()))
                .orElse(false);
    }

    private Optional<UUID> authenticatedUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken
                || authentication.getName() == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(authentication.getName()));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private boolean hasReadPermission(UUID userId, UUID organizationId) {
        return membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId)
                .map(membership -> membership.getRole() == MembershipRole.OWNER
                        || membership.getRole() == MembershipRole.ADMIN)
                .orElse(false);
    }

}
