package com.stanislavsharov.dpp.refreshsession.domain;

import com.stanislavsharov.dpp.user.domain.User;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class RefreshSessionTest {
    private final User user = mock(User.class);
    private final Instant expiry = Instant.now().plusSeconds(3600);

    @Test
    void newSessionIsActiveUntilExactExpiry() {
        RefreshSession session = new RefreshSession(user, "hash", expiry);
        assertSame(user, session.getUser());
        assertEquals("hash", session.getTokenHash());
        assertEquals(expiry, session.getExpiresAt());
        assertTrue(session.isActive(expiry.minusNanos(1)));
        assertFalse(session.isActive(expiry));
        assertTrue(session.isExpired(expiry.plusSeconds(1)));
        assertFalse(session.isRevoked());
    }

    @Test
    void revocationPreservesOriginalTimestampAndDisablesSession() {
        RefreshSession session = new RefreshSession(user, "hash", expiry);
        Instant now = Instant.now();
        session.revoke(now);
        session.revoke(now.plusSeconds(1));
        assertEquals(now, session.getRevokedAt());
        assertTrue(session.isRevoked());
        assertFalse(session.isActive(now));
        assertFalse(session.isExpired(now));
    }

    @Test
    void rejectsInvalidConstructorArguments() {
        assertThrows(NullPointerException.class, () -> new RefreshSession(null, "hash", expiry));
        assertThrows(NullPointerException.class, () -> new RefreshSession(user, null, expiry));
        assertThrows(NullPointerException.class, () -> new RefreshSession(user, "hash", null));
        for (String hash : new String[]{"", "  ", "x".repeat(256)}) {
            assertThrows(IllegalArgumentException.class, () -> new RefreshSession(user, hash, expiry));
        }
        assertThrows(IllegalArgumentException.class, () -> new RefreshSession(user, "hash", Instant.EPOCH));
    }

    @Test
    void rejectsMissingTimeWithoutRevokingSession() {
        RefreshSession session = new RefreshSession(user, "hash", expiry);
        assertThrows(NullPointerException.class, () -> session.revoke(null));
        assertThrows(NullPointerException.class, () -> session.isActive(null));
        assertThrows(NullPointerException.class, () -> session.isExpired(null));
        assertFalse(session.isRevoked());
    }
}
