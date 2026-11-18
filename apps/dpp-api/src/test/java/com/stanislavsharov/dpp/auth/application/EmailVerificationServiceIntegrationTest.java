package com.stanislavsharov.dpp.auth.application;

import java.util.concurrent.Callable;
import org.mockito.ArgumentCaptor;

import com.stanislavsharov.dpp.auth.domain.EmailVerificationToken;
import com.stanislavsharov.dpp.auth.domain.InvalidVerificationTokenException;
import com.stanislavsharov.dpp.auth.persistence.EmailVerificationTokenRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.email-verification.cleanup-cron=-"})
@Import({EmailVerificationService.class, VerificationTokenGenerator.class, VerificationEmailRequestedListener.class,
        VerificationResendRateLimiter.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EmailVerificationServiceIntegrationTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired private EmailVerificationService service;
    @Autowired private VerificationTokenGenerator generator;
    @Autowired private EmailVerificationTokenRepository tokens;
    @Autowired private UserRepository users;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoBean private VerificationEmailSender sender;
    private User user;

    @BeforeEach
    void setUp() {
        tokens.deleteAll();
        users.deleteAll();
        user = users.saveAndFlush(new User("verify@example.com", "password-hash"));
    }

    @Test
    void verificationCommitsBothTimestampsAndRejectsReplay() {
        EmailVerificationToken token = saveToken("valid", Instant.now().plusSeconds(3600));

        service.verifyEmail("valid");

        Instant verifiedAt = users.findById(user.getId()).orElseThrow().getEmailVerifiedAt();
        assertNotNull(verifiedAt);
        assertEquals(verifiedAt, tokens.findById(token.getId()).orElseThrow().getUsedAt());
        assertThrows(InvalidVerificationTokenException.class, () -> service.verifyEmail("valid"));
        assertEquals(verifiedAt, users.findById(user.getId()).orElseThrow().getEmailVerifiedAt());
    }

    @Test
    void expiredTokenDoesNotChangeUserOrToken() {
        EmailVerificationToken token = saveToken("expired", Instant.now().minusSeconds(1));
        assertThrows(InvalidVerificationTokenException.class, () -> service.verifyEmail("expired"));
        assertUnchanged(token);
    }

    @Test
    void usedTokenCannotVerifyUser() {
        EmailVerificationToken token = saveToken("used", Instant.now().plusSeconds(3600));
        token.markUsed(Instant.now().minusSeconds(60));
        tokens.saveAndFlush(token);
        Instant usedAt = tokens.findById(token.getId()).orElseThrow().getUsedAt();

        assertThrows(InvalidVerificationTokenException.class, () -> service.verifyEmail("used"));

        assertNull(users.findById(user.getId()).orElseThrow().getEmailVerifiedAt());
        assertEquals(usedAt, tokens.findById(token.getId()).orElseThrow().getUsedAt());
    }

    @Test
    void unknownTokenIsRejected() {
        assertThrows(InvalidVerificationTokenException.class, () -> service.verifyEmail("unknown"));
        assertNull(users.findById(user.getId()).orElseThrow().getEmailVerifiedAt());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void missingTokenIsRejected(String rawToken) {
        assertThrows(InvalidVerificationTokenException.class, () -> service.verifyEmail(rawToken));
    }

    @Test
    void rollbackRevertsBothTimestamps() {
        EmailVerificationToken token = saveToken("rollback", Instant.now().plusSeconds(3600));
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    service.verifyEmail("rollback");
                    users.flush();
                    tokens.flush();
                    throw new IllegalStateException("Force rollback after database writes");
                }));
        assertUnchanged(token);
    }

    @Test
    void concurrentRequestsCanVerifyOnlyOnce() throws Exception {
        EmailVerificationToken token = saveToken("concurrent", Instant.now().plusSeconds(3600));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> attempt = () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
            try {
                service.verifyEmail("concurrent");
                return true;
            } catch (InvalidVerificationTokenException exception) {
                return false;
            }
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(attempt);
            var second = executor.submit(attempt);
            try {
                assertTrue(ready.await(10, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            assertNotEquals(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        }
        assertNotNull(users.findById(user.getId()).orElseThrow().getEmailVerifiedAt());
        assertNotNull(tokens.findById(token.getId()).orElseThrow().getUsedAt());
    }

    @Test
    void emailIsSentOnlyAfterCommitAndOnlyHashIsStored() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            service.issueToken(user);
            verifyNoInteractions(sender);
        });
        var rawToken = ArgumentCaptor.forClass(String.class);
        verify(sender).sendVerificationEmail(eq(user.getEmail()), rawToken.capture());
        assertTrue(tokens.findByTokenHash(generator.hashToken(rawToken.getValue())).isPresent());
        assertTrue(tokens.findByTokenHash(rawToken.getValue()).isEmpty());
    }

    @Test
    void rollbackDoesNotSendEmailOrKeepToken() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            service.issueToken(user);
            tokens.flush();
            status.setRollbackOnly();
        });
        verifyNoInteractions(sender);
        assertEquals(0, tokens.count());
    }

    private EmailVerificationToken saveToken(String rawToken, Instant expiresAt) {
        return tokens.saveAndFlush(new EmailVerificationToken(user.getId(), generator.hashToken(rawToken), expiresAt));
    }

    private void assertUnchanged(EmailVerificationToken token) {
        assertNull(users.findById(user.getId()).orElseThrow().getEmailVerifiedAt());
        assertNull(tokens.findById(token.getId()).orElseThrow().getUsedAt());
    }
}
