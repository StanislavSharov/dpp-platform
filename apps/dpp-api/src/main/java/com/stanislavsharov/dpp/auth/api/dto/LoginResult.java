package com.stanislavsharov.dpp.auth.api.dto;

import com.stanislavsharov.dpp.user.domain.User;

public record LoginResult(String accessToken, User user) {}
