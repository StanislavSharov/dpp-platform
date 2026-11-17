package com.stanislavsharov.dpp.auth.api;

import com.stanislavsharov.dpp.auth.api.dto.LoginResult;
import com.stanislavsharov.dpp.auth.domain.VerificationResendRateLimitException;
import com.stanislavsharov.dpp.user.domain.User;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.stanislavsharov.dpp.auth.application.AuthService;
import com.stanislavsharov.dpp.auth.application.EmailVerificationService;
import com.stanislavsharov.dpp.auth.domain.InvalidVerificationTokenException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.stanislavsharov.dpp.auth.application.LoginRateLimiter;
import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.auth.domain.LoginRateLimitException;
import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.user.api.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import java.time.Duration;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthValidationTest {
    private final AuthService service = mock(AuthService.class);
    private final EmailVerificationService verificationService = mock(EmailVerificationService.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(service, new UserMapper(), Duration.ofMinutes(15), verificationService))
                .setControllerAdvice(new GlobalExceptionHandler()).setValidator(validator)
                .addMappedInterceptors(new String[]{"/api/auth/login"},
                        new LoginThrottleInterceptor(new LoginRateLimiter(5, 2, Duration.ofMinutes(15), 100)))
                .build();
    }

    @AfterEach
    void close() { validator.close(); }

    @Test
    void logoutAllClearsCookieWithoutRequiringRefreshCookie() throws Exception {
        mvc.perform(post("/api/auth/logout-all"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value("refresh_token", ""))
                .andExpect(cookie().maxAge("refresh_token", 0))
                .andExpect(cookie().path("refresh_token", "/api/auth"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().secure("refresh_token", true));
        verify(service).logoutAll();
    }

    @Test
    void refreshReadsCookieAndRotatesIt() throws Exception {
        var user = new User("user@example.com", "hash");
        when(service.refresh("old-token")).thenReturn(
                new LoginResult("new-access", "new-refresh", user));
        mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("refresh_token", "old-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.rawRefreshToken").doesNotExist())
                .andExpect(cookie().value("refresh_token", "new-refresh"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().secure("refresh_token", true))
                .andExpect(header().string("Cache-Control", "no-store"));
        verify(service).refresh("old-token");
    }

    @Test
    void missingOrRejectedRefreshReturnsUnauthorized() throws Exception {
        when(service.refresh(nullable(String.class))).thenThrow(new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(new jakarta.servlet.http.Cookie("refresh_token", "bad")))
                .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void resendReturnsNoContentAndDelegatesToService() throws Exception {
        mvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\"}"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(verificationService).resendVerification("test@example.com");
    }

    @Test
    void resendRejectsMissingAndMalformedEmail() throws Exception {
        for (String body : new String[]{"{}", "{\"email\":null}", "{\"email\":\" \"}", "{\"email\":\"invalid\"}"}) {
            mvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(verificationService);
    }

    @Test
    void resendRateLimitReturns429WithRetryAfter() throws Exception {
        doThrow(new VerificationResendRateLimitException(60))
                .when(verificationService).resendVerification("test@example.com");
        mvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\"}"))
                .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.code").value("VERIFICATION_RESEND_RATE_LIMITED"));
    }

    @Test
    void verificationReturnsNoContentAndPassesRawTokenToService() throws Exception {
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"raw-token\"}"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(verificationService).verifyEmail("raw-token");
    }

    @Test
    void invalidTokenReturns400InsteadOf500() throws Exception {
        doThrow(new InvalidVerificationTokenException()).when(verificationService).verifyEmail("bad-token");
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"bad-token\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"))
                .andExpect(jsonPath("$.message").value("Verification token is invalid, expired, or already used"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"token\":null}", "{\"token\":\"\"}", "{\"token\":\"   \"}"})
    void missingOrBlankTokenFailsValidationBeforeService(String body) throws Exception {
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.token").exists());
        verifyNoInteractions(verificationService);
    }

    @Test
    void weakPasswordReturnsFieldValidationError() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@example.com\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        verifyNoInteractions(service);
    }

    @Test
    void ipLimitCountsInvalidBodiesAndIgnoresSpoofedForwardedHeaders() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/auth/login").header("X-Forwarded-For", "192.0.2.99")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"));
        verifyNoInteractions(service);
    }

    @Test
    void accountLimitReturns429AndRetryAfter() throws Exception {
        when(service.login("a@example.com", "oldpass123")).thenThrow(new LoginRateLimitException(123));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@example.com\",\"password\":\"oldpass123\"}"))
                .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "123"));
    }

    @Test
    void existingShortPasswordReachesAuthentication() throws Exception {
        when(service.login("a@example.com", "oldpass123")).thenThrow(new InvalidCredentialsException());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@example.com\",\"password\":\"oldpass123\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        verify(service).login("a@example.com", "oldpass123");
    }
}
