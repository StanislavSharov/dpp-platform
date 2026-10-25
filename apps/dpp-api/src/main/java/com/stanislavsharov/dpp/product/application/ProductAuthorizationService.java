package com.stanislavsharov.dpp.product.application;


import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service("productAuth")

public class ProductAuthorizationService {

    private final ProductRepository productRepository;
    private final MembershipRepository membershipRepository;

    public ProductAuthorizationService (ProductRepository productRepository, MembershipRepository membershipRepository) {
        this.productRepository = productRepository;
        this.membershipRepository = membershipRepository;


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

    public boolean canReadProduct (Authentication authentication, UUID productId) {
        return authenticatedUserId(authentication)
                .filter(userId -> productId != null)
                .map(userId -> hasReadPermission(userId, productId))
                .orElse(false);
    }

    public boolean canDelete (Authentication authentication, UUID productId) {
        UUID userId = UUID.fromString(authentication.getName());
    }
}
