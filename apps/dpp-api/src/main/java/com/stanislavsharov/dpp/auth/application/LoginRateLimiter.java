package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.LoginRateLimitException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
public class LoginRateLimiter {
    private final Map<String, Window> windows = new HashMap<>();
    private final int accountLimit;
    private final int ipLimit;
    private final int maxEntries;
    private final long windowMillis;
    private final Clock clock;
    private long nextCleanup;

    @Autowired
    public LoginRateLimiter(
            @Value("${security.login.account-limit:5}") int accountLimit,
            @Value("${security.login.ip-limit:30}") int ipLimit,
            @Value("${security.login.window:PT15M}") Duration window,
            @Value("${security.login.max-entries:10000}") int maxEntries) {
        this(accountLimit, ipLimit, window, maxEntries, Clock.systemUTC());
    }

    LoginRateLimiter(int accountLimit, int ipLimit, Duration window, int maxEntries, Clock clock) {
        if (accountLimit < 1 || ipLimit < 1 || maxEntries < 1 || window.toMillis() < 1000) {
            throw new IllegalArgumentException("Login rate limits and window must be positive");
        }
        this.accountLimit = accountLimit;
        this.ipLimit = ipLimit;
        this.windowMillis = window.toMillis();
        this.maxEntries = maxEntries;
        this.clock = clock;
    }

    public void checkAccount(String normalizedEmail) {
        acquire("account:" + normalizedEmail, accountLimit);
    }

    public void checkIp(String address) {
        acquire("ip:" + address, ipLimit);
    }

    private synchronized void acquire(String key, int limit) {
        long now = clock.millis();
        if (now >= nextCleanup) {
            windows.values().removeIf(value -> value.expiresAt <= now);
            nextCleanup = now + Math.min(windowMillis, 60_000);
        }
        Window current = windows.get(key);
        if (current != null && current.expiresAt <= now) {
            windows.remove(key);
            current = null;
        }
        if (current == null) {
            // Do not evict active limits: rotating identities must not reset another account's budget.
            if (windows.size() >= maxEntries) {
                throw new LoginRateLimitException(Math.max(1, (nextCleanup - now + 999) / 1000));
            }
            current = new Window(now + windowMillis);
            windows.put(key, current);
        }
        if (current.attempts >= limit) {
            throw new LoginRateLimitException(Math.max(1, (current.expiresAt - now + 999) / 1000));
        }
        current.attempts++;
    }

    private static class Window {
        private final long expiresAt;
        private int attempts;
        private Window(long expiresAt) { this.expiresAt = expiresAt; }
    }
}
