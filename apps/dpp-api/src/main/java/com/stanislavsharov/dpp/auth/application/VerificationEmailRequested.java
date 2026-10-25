package com.stanislavsharov.dpp.auth.application;

public record VerificationEmailRequested(String recipientEmail, String rawToken) {
    @Override
    public String toString() {
        return "VerificationEmailRequested[redacted]";
    }
}
