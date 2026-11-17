package com.stanislavsharov.dpp.refreshsession.application;

import com.stanislavsharov.dpp.user.domain.User;

public record RefreshResult (User user, String rawToken) {}
