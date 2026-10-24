package com.stanislavsharov.dpp.auth.application;

public interface VerificationEmailSender {

    void sendVerificationEmail(
            String recipientEmail,
            String verificationUrl
    );
}