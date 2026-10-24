package com.stanislavsharov.dpp.auth.application;

public interface EmailVerificationService {

    void sendVerificationEmail(String recipientEmail, String rawToken);
}
