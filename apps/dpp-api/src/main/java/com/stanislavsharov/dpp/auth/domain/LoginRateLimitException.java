package com.stanislavsharov.dpp.auth.domain;

public class LoginRateLimitException extends RuntimeException {
    private final long retryAfter;

    public LoginRateLimitException(long retryAfter) {
        super("Too many login attempts. Please try again later.");
        this.retryAfter = retryAfter;
    }

    public long getRetryAfter() {
        return retryAfter;
    }
}
