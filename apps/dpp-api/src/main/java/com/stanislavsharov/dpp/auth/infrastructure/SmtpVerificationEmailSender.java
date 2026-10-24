package com.stanislavsharov.dpp.auth.infrastructure;

import com.stanislavsharov.dpp.auth.application.VerificationEmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Objects;

@Component
public class SmtpVerificationEmailSender
        implements VerificationEmailSender {

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String frontendBaseUrl;

    public SmtpVerificationEmailSender(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String fromAddress,
            @Value("${app.frontend.base-url}") String frontendBaseUrl
    ) {
        this.mailSender = Objects.requireNonNull(mailSender);
        this.fromAddress = Objects.requireNonNull(fromAddress);
        this.frontendBaseUrl = Objects.requireNonNull(frontendBaseUrl);
    }

    @Override
    public void sendVerificationEmail(
            String recipientEmail,
            String rawToken
    ) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException("Recipient email is required");
        }

        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Verification token is required");
        }

        // 1. Build verification URL
        String verificationUrl = UriComponentsBuilder
                .fromUriString(frontendBaseUrl)
                .path("/verify-email")
                .queryParam("token", rawToken)
                .build()
                .encode()
                .toUriString();

        // 2. Create email message
        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromAddress);
        message.setTo(recipientEmail);
        message.setSubject("Confirm your DPP account");

        message.setText("""
                Welcome to DPP Platform!

                To activate your account, please confirm
                your email address using this link:

                %s

                This verification link expires in 24 hours.

                If you did not create this account,
                please ignore this message.
                """.formatted(verificationUrl));

        // 3. Send message
        mailSender.send(message);
    }
}