package com.stanislavsharov.dpp.common.security;

import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;

public final class CurrentUser {
    private CurrentUser() {}
    public static UUID id() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken)
            throw new AccessDeniedException("Authentication required");
        try { return UUID.fromString(auth.getName()); }
        catch (IllegalArgumentException | NullPointerException ex) { throw new AccessDeniedException("Invalid identity"); }
    }
}
