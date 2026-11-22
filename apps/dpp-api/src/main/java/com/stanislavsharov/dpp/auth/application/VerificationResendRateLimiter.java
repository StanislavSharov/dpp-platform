package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.LoginRateLimitException;
import com.stanislavsharov.dpp.auth.domain.VerificationResendRateLimitException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.time.Duration;

@Component
public class VerificationResendRateLimiter {
    private final LoginRateLimiter cooldown;
    private final LoginRateLimiter hourly;

    public VerificationResendRateLimiter(
            @Value("${security.verification-resend.cooldown:PT10S}") Duration cooldown,
            @Value("${security.verification-resend.email-limit:30}") int emailLimit,
            @Value("${security.verification-resend.ip-limit:100}") int ipLimit,
            @Value("${security.verification-resend.max-entries:10000}") int maxEntries) {
        this.cooldown = new LoginRateLimiter(1, 1, cooldown, maxEntries);
        this.hourly = new LoginRateLimiter(emailLimit, ipLimit, Duration.ofHours(1), maxEntries);
    }

    public synchronized void checkEmail(String normalizedEmail) {
        try {
            cooldown.checkAccount(normalizedEmail);
            hourly.checkAccount(normalizedEmail);
        } catch (LoginRateLimitException exception) {
            throw new VerificationResendRateLimitException(exception.getRetryAfter());
        }
    }

    public void checkIp(String address) {
        try {
            hourly.checkIp(address);
        } catch (LoginRateLimitException exception) {
            throw new VerificationResendRateLimitException(exception.getRetryAfter());
        }
    }
}
