package com.stanislavsharov.dpp.auth.application;

import com.stanislavsharov.dpp.auth.domain.InvalidRegistrationException;
import com.stanislavsharov.dpp.auth.domain.LoginRateLimitException;
import com.stanislavsharov.dpp.refreshsession.application.RefreshResult;
import com.stanislavsharov.dpp.refreshsession.application.RefreshTokenService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.stanislavsharov.dpp.auth.api.AuthController;
import com.stanislavsharov.dpp.auth.api.dto.LoginRequest;
import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.common.security.jwt.JwtTokenService;
import com.stanislavsharov.dpp.user.api.UserMapper;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtTokenService tokens = mock(JwtTokenService.class);
    private final RefreshTokenService refreshTokens =
            mock(RefreshTokenService.class);
    private final AuthService service = new AuthService(repository, encoder, tokens,
            new LoginRateLimiter(5, 30, Duration.ofMinutes(15), 100), mock(EmailVerificationService.class), refreshTokens);

    @Test
    void logoutAllUsesAuthenticatedUserOnly() {
        UUID id = UUID.randomUUID();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                id.toString(), null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            service.logoutAll();
            verify(refreshTokens).revokeAllRefreshTokens(id);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void logoutAllRejectsMissingAuthentication() {
        SecurityContextHolder.clearContext();
        assertThrows(ResponseStatusException.class, service::logoutAll);
        verifyNoInteractions(refreshTokens);
    }

    @Test
    void refreshIssuesAccessTokenForSessionOwner() {
        UUID id = UUID.randomUUID();
        User user = new User("user@example.com", "hash");
        ReflectionTestUtils.setField(user, "id", id);
        when(refreshTokens.refresh("old-refresh")).thenReturn(
                new RefreshResult(user, "new-refresh"));
        when(tokens.generateAccessToken(id)).thenReturn("new-access");

        var result = service.refresh("old-refresh");

        assertEquals("new-access", result.accessToken());
        assertEquals("new-refresh", result.rawRefreshToken());
        assertSame(user, result.user());
        verify(refreshTokens).refresh("old-refresh");
        verify(tokens).generateAccessToken(id);
        verifyNoInteractions(repository);
    }

    @Test
    void rejectedRefreshDoesNotGenerateAccessToken() {
        when(refreshTokens.refresh("bad")).thenThrow(new ResponseStatusException(
                HttpStatus.UNAUTHORIZED));
        assertThrows(ResponseStatusException.class, () -> service.refresh("bad"));
        verifyNoInteractions(tokens);
    }

    @Test
    void loginReturnsTokenMetadataAndAuthenticatedUser() {
        UUID id = UUID.randomUUID();
        User user = new User("user@example.com", "password-hash");
        user.verifyEmail(Instant.parse("2026-01-01T00:00:00Z"));
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "firstName", "Jane");
        ReflectionTestUtils.setField(user, "lastName", "Doe");
        when(repository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("password123", "password-hash")).thenReturn(true);
        when(tokens.generateAccessToken(id)).thenReturn("access-token");
        AuthController controller = new AuthController(service, new UserMapper(), Duration.ofMinutes(15),
                mock(EmailVerificationService.class));

        var response = controller.login(new LoginRequest(" USER@example.com ", "password123")).getBody();

        assertNotNull(response);
        assertEquals("access-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(900, response.expiresIn());
        assertEquals(id, response.user().id());
        assertEquals("user@example.com", response.user().email());
        assertEquals("Jane", response.user().firstName());
        assertEquals("Doe", response.user().lastName());
        verify(repository).findByEmail("user@example.com");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void invalidPasswordDoesNotIssueToken() {
        when(repository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(new User("user@example.com", "password-hash")));
        when(encoder.matches("wrong-password", "password-hash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> service.login("user@example.com", "wrong-password"));
        verifyNoInteractions(tokens);
    }

    @Test
    void repeatedUnknownAccountAttemptsAreThrottledBeforeDatabaseAndHashing() {
        when(repository.findByEmail("user@example.com")).thenReturn(Optional.empty());
        for (int i = 0; i < 5; i++) {
            assertThrows(InvalidCredentialsException.class,
                    () -> service.login(" USER@example.com ", "wrong-password"));
        }
        assertThrows(LoginRateLimitException.class,
                () -> service.login("user@example.com", "wrong-password"));
        verify(repository, times(5)).findByEmail("user@example.com");
        verify(encoder, times(5)).matches(eq("wrong-password"), nullable(String.class));
        verifyNoInteractions(tokens);
    }

    @Test
    void rejectsOversizeLoginPasswordBeforeEncoder() {
        clearInvocations(encoder);
        assertThrows(InvalidCredentialsException.class,
                () -> service.login("user@example.com", "я".repeat(37)));
        verifyNoInteractions(repository, encoder, tokens);
    }

    @Test
    void weakRegistrationFailsBeforeDatabaseOrEncoding() {
        clearInvocations(encoder);
        assertThrows(InvalidRegistrationException.class,
                () -> service.register("passwordpassword", "user@example.com"));
        verifyNoInteractions(repository, encoder, tokens);
    }
}
