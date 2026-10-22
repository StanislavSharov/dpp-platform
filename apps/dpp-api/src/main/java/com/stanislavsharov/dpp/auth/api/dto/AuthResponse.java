package com.stanislavsharov.dpp.auth.api.dto;

import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserResponse user
) {
    public record UserResponse(
            UUID id,
            String email,
            String firstName,
            String lastName
    ) {}
}
