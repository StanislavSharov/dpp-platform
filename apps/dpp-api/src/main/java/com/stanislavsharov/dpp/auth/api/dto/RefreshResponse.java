package com.stanislavsharov.dpp.auth.api.dto;

import com.stanislavsharov.dpp.user.domain.User;

import java.util.Optional;

public record RefreshResponse(User user, String accesToken, Optional<String> rawToken) {}
