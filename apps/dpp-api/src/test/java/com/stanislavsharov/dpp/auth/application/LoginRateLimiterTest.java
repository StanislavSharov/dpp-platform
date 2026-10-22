package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.LoginRateLimitException;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginRateLimiterTest {
    private final Clock clock = mock(Clock.class);
    private final LoginRateLimiter limiter = new LoginRateLimiter(5, 30, Duration.ofMinutes(15), 100, clock);

    @Test
    void accountLimitExpiresWithoutExtendingOnBlockedRequests() {
        for (int i = 0; i < 5; i++) limiter.checkAccount("a@example.com");
        assertEquals(900, assertThrows(LoginRateLimitException.class,
                () -> limiter.checkAccount("a@example.com")).getRetryAfter());
        when(clock.millis()).thenReturn(899_000L);
        assertEquals(1, assertThrows(LoginRateLimitException.class,
                () -> limiter.checkAccount("a@example.com")).getRetryAfter());
        when(clock.millis()).thenReturn(900_000L);
        assertDoesNotThrow(() -> limiter.checkAccount("a@example.com"));
    }

    @Test
    void ipBudgetIsIndependentOfAccountBudget() {
        for (int i = 0; i < 30; i++) limiter.checkIp("192.0.2.1");
        assertThrows(LoginRateLimitException.class, () -> limiter.checkIp("192.0.2.1"));
        assertDoesNotThrow(() -> limiter.checkIp("192.0.2.2"));
        assertDoesNotThrow(() -> limiter.checkAccount("a@example.com"));
    }

    @Test
    void concurrentRequestsCannotExceedBudget() {
        AtomicInteger accepted = new AtomicInteger();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 50; i++) executor.submit(() -> {
                try {
                    limiter.checkAccount("a@example.com");
                    accepted.incrementAndGet();
                } catch (LoginRateLimitException ignored) { }
            });
        }
        assertEquals(5, accepted.get());
    }

    @Test
    void fullStoreRejectsNewKeysWithoutEvictingActiveLimits() {
        var small = new LoginRateLimiter(1, 1, Duration.ofSeconds(60), 1, clock);
        small.checkAccount("a@example.com");
        assertThrows(LoginRateLimitException.class, () -> small.checkAccount("b@example.com"));
        assertThrows(LoginRateLimitException.class, () -> small.checkAccount("a@example.com"));
        when(clock.millis()).thenReturn(60_000L);
        assertDoesNotThrow(() -> small.checkAccount("b@example.com"));
    }
}
