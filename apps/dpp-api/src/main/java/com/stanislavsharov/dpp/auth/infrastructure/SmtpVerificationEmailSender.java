package com.stanislavsharov.dpp.auth.infrastructure;

import com.stanislavsharov.dpp.auth.application.EmailVerificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class SmtpVerificationEmailSender implements EmailVerificationService {
    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpVerificationEmailSender(JavaMailSender mailSender,
                                       @Value("${app.mail.from}") String fromAddress) {
        this.mailSender = Objects.requireNonNull(mailSender, "mailSender cannot be null");
        if (fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalArgumentException("app.mail.from must not be blank");
        }
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendVerificationEmail(String recipientEmail, String rawToken) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException("recipientEmail must not be blank");
        }
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("rawToken must not be blank");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipientEmail);
        message.setSubject("Verify your email address");
        message.setText("""
                Please use the following token to verify your email address:

                %s

                If you did not request this verification, you can ignore this email.
                """.formatted(rawToken));

        mailSender.send(message);
    }
}
