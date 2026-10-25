package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.persistence.EmailVerificationTokenRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class EmailVerificationTokenCleanup {
    private final EmailVerificationTokenRepository tokenRepository;

    public EmailVerificationTokenCleanup(EmailVerificationTokenRepository tokenRepository) {
        this.tokenRepository = tokenRepository;
    }

    @Scheduled(cron = "${app.email-verification.cleanup-cron:0 0 * * * *}", zone = "UTC")
    @Transactional
    public void deleteExpiredTokens() {
        tokenRepository.deleteExpiredTokens(Instant.now());
    }
}
