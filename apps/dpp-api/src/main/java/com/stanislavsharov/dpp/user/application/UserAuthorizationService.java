package com.stanislavsharov.dpp.user.application;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service("userAuth")
public class UserAuthorizationService {

    public boolean canReadUser(
            UUID userId,
            Authentication authentication
    ) {

        UUID id = UUID.fromString(authentication.getName());

        if (userId != id) {
            return false;
        }

        return true;
    }
}