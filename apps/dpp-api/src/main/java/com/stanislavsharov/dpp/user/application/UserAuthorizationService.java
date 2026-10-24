package com.stanislavsharov.dpp.user.application;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service("userAuth")
public class UserAuthorizationService {

    public boolean canReadUser(
            UUID userId,
            Authentication authentication
    ) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken
                || authentication.getName() == null) {
            return false;
        }

        UUID id = UUID.fromString(authentication.getName());

        return userId != null && userId.equals(id);
    }
}