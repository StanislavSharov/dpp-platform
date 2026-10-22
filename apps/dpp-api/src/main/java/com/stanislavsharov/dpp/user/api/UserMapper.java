package com.stanislavsharov.dpp.user.api;

import com.stanislavsharov.dpp.auth.api.dto.AuthResponse;
import com.stanislavsharov.dpp.user.api.dto.UserResponse;
import com.stanislavsharov.dpp.user.domain.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public AuthResponse.UserResponse toAuthResponse(User user) {
        return new AuthResponse.UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName());
    }

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getLastName(),
                user.getFirstName(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
