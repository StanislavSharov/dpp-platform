package com.stanislavsharov.dpp.refreshsession.application;

import com.stanislavsharov.dpp.refreshsession.domain.RefreshSession;
import java.time.Instant;
import org.junit.jupiter.api.Assertions;
import org.springframework.web.server.ResponseStatusException;

import com.stanislavsharov.dpp.refreshsession.persistence.RefreshSessionRepository;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import com.stanislavsharov.dpp.user.domain.User;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.util.Optional;
import static org.mockito.Mockito.*;

class RefreshTokenServiceTest {
    @Test
    void revokedSessionCannotCreateReplacement() {
        var sessions = mock(RefreshSessionRepository.class);
        var users = mock(UserRepository.class);
        var service = new RefreshTokenService(sessions, users);
        UUID id = UUID.randomUUID();
        User user = mock(User.class);
        var session = new RefreshSession(user, service.hashToken("old"), Instant.now().plusSeconds(3600));
        session.revoke(Instant.now());
        when(sessions.findRefreshSessionByTokenHash(service.hashToken("old"))).thenReturn(Optional.of(session));
        var exception = Assertions.assertThrows(ResponseStatusException.class,
                () -> service.refresh("old"));
        Assertions.assertEquals(401, exception.getStatusCode().value());
        verify(sessions, never()).save(any());
    }

    @Test
    void invalidUserIdCannotRevokeAnySessions() {
        var sessions = mock(RefreshSessionRepository.class);
        var users = mock(UserRepository.class);
        var service = new RefreshTokenService(sessions, users);
        Assertions.assertThrows(RuntimeException.class, () -> service.revokeAllRefreshTokens(null));
        Assertions.assertThrows(RuntimeException.class, () -> service.revokeAllRefreshTokens(new UUID(0, 0)));
        verifyNoInteractions(users, sessions);
    }

    @Test
    void logoutAllLocksUserBeforeRevokingSessionsAndAllowsRepeatedCalls() {
        var sessions = mock(RefreshSessionRepository.class);
        var users = mock(UserRepository.class);
        var service = new RefreshTokenService(sessions, users);
        UUID id = UUID.randomUUID();
        when(users.findByIdForUpdate(id)).thenReturn(Optional.of(mock(User.class)));
        when(sessions.revokeAllByUserId(eq(id), any())).thenReturn(3, 0);
        service.revokeAllRefreshTokens(id);
        service.revokeAllRefreshTokens(id);
        var order = inOrder(users, sessions);
        order.verify(users).findByIdForUpdate(id);
        order.verify(sessions).revokeAllByUserId(eq(id), any());
        order.verify(users).findByIdForUpdate(id);
        order.verify(sessions).revokeAllByUserId(eq(id), any());
        verifyNoMoreInteractions(sessions);
    }
}
