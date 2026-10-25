package com.stanislavsharov.dpp.auth.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class VerificationEmailRequestedListener {
    private static final Logger log = LoggerFactory.getLogger(VerificationEmailRequestedListener.class);
    private final VerificationEmailSender emailSender;

    public VerificationEmailRequestedListener(VerificationEmailSender emailSender) {
        this.emailSender = emailSender;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVerificationEmailRequested(VerificationEmailRequested event) {
        try {
            emailSender.sendVerificationEmail(event.recipientEmail(), event.rawToken());
        } catch (MailException exception) {
            log.error("Verification email delivery failed after registration commit ({})",
                    exception.getClass().getSimpleName());
        }
    }
}
