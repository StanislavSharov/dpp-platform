package com.stanislavsharov.dpp.auth.application;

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
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtTokenService tokens = mock(JwtTokenService.class);
    private final AuthService service = new AuthService(repository, encoder, tokens);

    @Test
    void loginReturnsTokenMetadataAndAuthenticatedUser() {
        UUID id = UUID.randomUUID();
        User user = new User("user@example.com", "password-hash");
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "firstName", "Jane");
        ReflectionTestUtils.setField(user, "lastName", "Doe");
        when(repository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("password123", "password-hash")).thenReturn(true);
        when(tokens.generateAccessToken(id)).thenReturn("access-token");
        AuthController controller = new AuthController(service, new UserMapper(), Duration.ofMinutes(15));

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
}
