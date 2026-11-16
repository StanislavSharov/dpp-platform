package com.stanislavsharov.dpp.auth.domain;

public class VerificationResendRateLimitException extends RuntimeException {
    private final long retryAfter;

    public VerificationResendRateLimitException(long retryAfter) {
        super("Too many verification requests. Please try again later.");
        this.retryAfter = retryAfter;
    }

    public long getRetryAfter() { return retryAfter; }
}
