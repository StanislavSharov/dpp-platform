package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.user.domain.User;

public record LoginResult(String accessToken, User user) {}
