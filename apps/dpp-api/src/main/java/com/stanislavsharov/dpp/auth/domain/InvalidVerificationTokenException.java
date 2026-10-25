package com.stanislavsharov.dpp.auth.domain;

public class InvalidVerificationTokenException extends RuntimeException {

    public InvalidVerificationTokenException() {
        super("Verification token is invalid, expired, or already used");
    }
}
