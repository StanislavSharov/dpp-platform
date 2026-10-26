package com.stanislavsharov.dpp.product.application;

import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service("productAuth")
public class ProductAuthorizationService {
    private final MembershipRepository membershipRepository;

    public ProductAuthorizationService(MembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    public boolean canRead(UUID organizationId, Authentication authentication) {
        return hasRole(organizationId, authentication, Set.of(
                MembershipRole.OWNER, MembershipRole.ADMIN, MembershipRole.EDITOR, MembershipRole.VIEWER));
    }

    public boolean canCreate(UUID organizationId, Authentication authentication) {
        return hasRole(organizationId, authentication, Set.of(
                MembershipRole.OWNER, MembershipRole.ADMIN, MembershipRole.EDITOR));
    }

    public boolean canUpdate(UUID organizationId, Authentication authentication) {
        return canCreate(organizationId, authentication);
    }

    public boolean canDelete(UUID organizationId, Authentication authentication) {
        return hasRole(organizationId, authentication, Set.of(MembershipRole.OWNER, MembershipRole.ADMIN));
    }

    private boolean hasRole(UUID organizationId, Authentication authentication, Set<MembershipRole> allowedRoles) {
        if (organizationId == null) {
            return false;
        }
        return authenticatedUserId(authentication)
                .flatMap(userId -> membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId))
                .map(membership -> membership.getRole() != null && allowedRoles.contains(membership.getRole()))
                .orElse(false);
    }

    private Optional<UUID> authenticatedUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(authentication.getName()));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
