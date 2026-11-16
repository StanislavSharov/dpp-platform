package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.EmailVerificationToken;
import com.stanislavsharov.dpp.auth.domain.InvalidVerificationTokenException;
import com.stanislavsharov.dpp.auth.persistence.EmailVerificationTokenRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class EmailVerificationService {
    private final VerificationTokenGenerator tokenGenerator;
    private final EmailVerificationTokenRepository tokenRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final UserRepository userRepository;
    private final VerificationResendRateLimiter resendRateLimiter;

    public EmailVerificationService(VerificationTokenGenerator tokenGenerator,
                                    EmailVerificationTokenRepository tokenRepository,
                                    ApplicationEventPublisher eventPublisher,
                                    UserRepository userRepository,
                                    VerificationResendRateLimiter resendRateLimiter) {
        this.tokenGenerator = tokenGenerator;
        this.tokenRepository = tokenRepository;
        this.eventPublisher = eventPublisher;
        this.userRepository = userRepository;
        this.resendRateLimiter = resendRateLimiter;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void issueToken(User user) {
        String rawToken = tokenGenerator.generateToken();
        String tokenHash = tokenGenerator.hashToken(rawToken);
        Instant expiresAt = Instant.now().plus(Duration.ofHours(2));

        tokenRepository.save(new EmailVerificationToken(user.getId(), tokenHash, expiresAt));
        eventPublisher.publishEvent(new VerificationEmailRequested(user.getEmail(), rawToken));
    }

    @Transactional
    public void verifyEmail (String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidVerificationTokenException();
        }

        String hashedToken = tokenGenerator.hashToken(rawToken);

        EmailVerificationToken token = tokenRepository
                .findByTokenHash(hashedToken)
                .orElseThrow(InvalidVerificationTokenException::new);

        User user = userRepository.findByIdForUpdate(token.getUserId())
                .orElseThrow(InvalidVerificationTokenException::new);


        Instant now = Instant.now();

        if (token.getUsedAt() != null
                || !now.isBefore(token.getExpiresAt())
                || user.getEmailVerifiedAt() != null) {
            throw new InvalidVerificationTokenException();
        }

        user.verifyEmail(now);
        token.markUsed(now);

    }
    @Transactional
    public void resendVerification (String email) {
        if (email == null || email.isBlank() || email.length() > 254) {
            throw new InvalidParameterException("A valid email is required");
        }
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        resendRateLimiter.checkEmail(normalizedEmail);
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null || user.getEmailVerifiedAt() != null) return;
        issueToken(user);
    }

}
