package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.VerificationResendRateLimitException;
import com.stanislavsharov.dpp.auth.persistence.EmailVerificationTokenRepository;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VerificationResendTest {
    private final UserRepository users = mock(UserRepository.class);
    private final VerificationTokenGenerator generator = mock(VerificationTokenGenerator.class);
    private final EmailVerificationTokenRepository tokens = mock(EmailVerificationTokenRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final VerificationResendRateLimiter limiter = new VerificationResendRateLimiter(Duration.ofMinutes(1), 5, 2, 100);
    private final EmailVerificationService service = new EmailVerificationService(generator, tokens, events, users, limiter);

    @Test void invalidEmailDoesNotQueryDatabase() {
        for (String email : new String[]{null, "", "   "}) {
            assertThrows(InvalidParameterException.class, () -> service.resendVerification(email));
        }
        verifyNoInteractions(users, tokens, events);
    }

    @Test void missingAndVerifiedAccountsReturnNormallyWithoutIssuingTokens() {
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        var user = new User("verified@example.com", "hash");
        user.verifyEmail(Instant.now());
        when(users.findByEmail("verified@example.com")).thenReturn(Optional.of(user));
        service.resendVerification("missing@example.com");
        service.resendVerification("verified@example.com");
        verifyNoInteractions(generator, tokens, events);
    }

    @Test void normalizesEmailAndIssuesOnlyOneTokenDuringCooldown() {
        var user = mock(User.class);
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getEmail()).thenReturn("test@example.com");
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(generator.generateToken()).thenReturn("raw");
        when(generator.hashToken("raw")).thenReturn("hash");
        service.resendVerification(" Test@Example.com ");
        assertThrows(VerificationResendRateLimitException.class, () -> service.resendVerification("test@example.com"));
        verify(tokens).save(any());
        verify(events).publishEvent(any(VerificationEmailRequested.class));
        verify(users).findByEmail("test@example.com");
    }

    @Test void ipBudgetIsSeparateFromEmailBudget() {
        limiter.checkIp("127.0.0.1");
        limiter.checkIp("127.0.0.1");
        var exception = assertThrows(VerificationResendRateLimitException.class, () -> limiter.checkIp("127.0.0.1"));
        assertTrue(exception.getRetryAfter() > 0);
        assertDoesNotThrow(() -> limiter.checkEmail("test@example.com"));
    }
}
