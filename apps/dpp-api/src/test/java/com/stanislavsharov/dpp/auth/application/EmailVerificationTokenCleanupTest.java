package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.EmailVerificationToken;
import com.stanislavsharov.dpp.auth.persistence.EmailVerificationTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.email-verification.cleanup-cron=-"})
@Import(EmailVerificationTokenCleanup.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class EmailVerificationTokenCleanupTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired private EmailVerificationTokenRepository repository;
    @Autowired private EmailVerificationTokenCleanup cleanup;
    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void clearTokens() { repository.deleteAll(); }

    @Test
    void deletesExpiredAndBoundaryTokensButPreservesFutureTokens() {
        Instant cutoff = Instant.parse("2026-01-01T12:00:00Z");
        var expired = saveToken(cutoff.minusSeconds(1), false);
        var boundary = saveToken(cutoff, false);
        var future = saveToken(cutoff.plusSeconds(1), false);
        var usedExpired = saveToken(cutoff.minusSeconds(1), true);
        var usedFuture = saveToken(cutoff.plusSeconds(1), true);

        Integer deleted = new TransactionTemplate(transactionManager)
                .execute(status -> repository.deleteExpiredTokens(cutoff));

        assertEquals(3, deleted);
        assertFalse(repository.existsById(expired.getId()));
        assertFalse(repository.existsById(boundary.getId()));
        assertFalse(repository.existsById(usedExpired.getId()));
        assertTrue(repository.existsById(future.getId()));
        assertTrue(repository.existsById(usedFuture.getId()));
    }

    @Test
    void cleanupCommitsDeletionAndCanBeRepeated() {
        var expired = saveToken(Instant.now().minusSeconds(3600), false);
        var future = saveToken(Instant.now().plusSeconds(3600), false);

        cleanup.deleteExpiredTokens();
        cleanup.deleteExpiredTokens();

        assertFalse(repository.existsById(expired.getId()));
        assertTrue(repository.existsById(future.getId()));
        assertEquals(1, repository.count());
    }

    @Test
    void emptyTableDoesNotCauseFailure() {
        assertDoesNotThrow(cleanup::deleteExpiredTokens);
        assertEquals(0, repository.count());
    }

    private EmailVerificationToken saveToken(Instant expiresAt, boolean used) {
        var token = new EmailVerificationToken(UUID.randomUUID(), UUID.randomUUID().toString(), expiresAt);
        if (used) token.markUsed(expiresAt.minusSeconds(60));
        return repository.saveAndFlush(token);
    }
}
