package com.stanislavsharov.dpp.product_category.application;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service("productCategoryAuth")
public class ProductCategoryAuthorizationService {

    public boolean canCreate(Authentication authentication) {
        return isSystemAdmin(authentication);
    }

    public boolean canFindAll(Authentication authentication) {
        return isAuthenticatedUser(authentication);
    }

    public boolean canFindById(UUID categoryId, Authentication authentication) {
        return isValidId(categoryId) && isAuthenticatedUser(authentication);
    }

    public boolean canUpdate(UUID categoryId, Authentication authentication) {
        return isValidId(categoryId) && isSystemAdmin(authentication);
    }

    public boolean canDelete(UUID categoryId, Authentication authentication) {
        return isValidId(categoryId) && isSystemAdmin(authentication);
    }

    private boolean isSystemAdmin(Authentication authentication) {
        // This is a global authority, never an organization's MembershipRole.ADMIN.
        return isAuthenticatedUser(authentication) && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private boolean isAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
            return false;
        }
        try {
            return isValidId(UUID.fromString(authentication.getName()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean isValidId(UUID id) {
        return id != null && (id.getMostSignificantBits() != 0 || id.getLeastSignificantBits() != 0);
    }
}
