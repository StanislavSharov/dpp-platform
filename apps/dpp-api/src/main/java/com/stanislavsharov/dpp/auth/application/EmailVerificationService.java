package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.EmailVerificationToken;
import com.stanislavsharov.dpp.auth.persistence.EmailVerificationTokenRepository;
import com.stanislavsharov.dpp.user.domain.User;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class EmailVerificationService {
    private final VerificationTokenGenerator tokenGenerator;
    private final EmailVerificationTokenRepository tokenRepository;
    private final ApplicationEventPublisher eventPublisher;

    public EmailVerificationService(VerificationTokenGenerator tokenGenerator,
                                    EmailVerificationTokenRepository tokenRepository,
                                    ApplicationEventPublisher eventPublisher) {
        this.tokenGenerator = tokenGenerator;
        this.tokenRepository = tokenRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void issueToken(User user) {
        String rawToken = tokenGenerator.generateToken();
        String tokenHash = tokenGenerator.hashToken(rawToken);
        Instant expiresAt = Instant.now().plus(Duration.ofHours(2));

        tokenRepository.save(new EmailVerificationToken(user.getId(), tokenHash, expiresAt));
        eventPublisher.publishEvent(new VerificationEmailRequested(user.getEmail(), rawToken));
    }

}
