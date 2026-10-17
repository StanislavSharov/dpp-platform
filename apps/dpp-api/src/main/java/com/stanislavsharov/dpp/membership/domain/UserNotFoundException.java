package com.stanislavsharov.dpp.membership.domain;

import java.util.UUID;

public class UserNotFoundException extends RuntimeException{
    public UserNotFoundException(UUID userId) {
        super("Organization not found: " + userId);
    }
}
