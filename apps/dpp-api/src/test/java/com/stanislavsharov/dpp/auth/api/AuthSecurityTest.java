package com.stanislavsharov.dpp.auth.api;

import java.util.UUID;

import com.stanislavsharov.dpp.auth.application.AuthService;
import com.stanislavsharov.dpp.auth.application.EmailVerificationService;
import com.stanislavsharov.dpp.auth.api.dto.LoginResult;
import com.stanislavsharov.dpp.common.security.SecurityConfig;
import com.stanislavsharov.dpp.user.api.UserMapper;
import com.stanislavsharov.dpp.user.domain.User;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import java.time.Duration;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthSecurityTest {
    @Configuration
    @EnableWebSecurity
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class Config {
        @Bean AuthService authService() { return mock(AuthService.class); }
        @Bean JwtDecoder jwtDecoder() { return mock(JwtDecoder.class); }
        @Bean AuthController controller(AuthService auth) {
            return new AuthController(auth, new UserMapper(), Duration.ofMinutes(15), mock(EmailVerificationService.class));
        }
    }
    private AnnotationConfigWebApplicationContext context;
    private AuthService auth;
    private MockMvc mvc;

    @BeforeEach void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        auth = context.getBean(AuthService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }
    @AfterEach void close() { context.close(); }

    @Test void refreshCookieAloneCannotAuthorizeLogoutAll() throws Exception {
        mvc.perform(post("/api/auth/logout-all").cookie(new Cookie("refresh_token", "token")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(auth);
    }

    @Test void bearerAuthorizesLogoutAllAndClearsCookie() throws Exception {
        when(context.getBean(JwtDecoder.class).decode("access")).thenReturn(Jwt.withTokenValue("access")
                .header("alg", "RS256").subject(UUID.randomUUID().toString()).build());
        mvc.perform(post("/api/auth/logout-all").header("Authorization", "Bearer access"))
                .andExpect(status().isNoContent()).andExpect(cookie().maxAge("refresh_token", 0));
        verify(auth).logoutAll();
    }

    // Characterization of the current vulnerability, not a desired security contract.
    // MockMvc supplies the cookie; it does not simulate browser SameSite rules.
    @Test void csrfAuditRefreshCurrentlyAcceptsForeignOriginWithoutCsrfToken() throws Exception {
        when(auth.refresh("token")).thenReturn(new LoginResult("access", "rotated", new User("test@example.com", "hash")));
        mvc.perform(post("/api/auth/refresh").header("Origin", "https://untrusted.example.com")
                        .header("Sec-Fetch-Site", "same-site").cookie(new Cookie("refresh_token", "token")))
                .andExpect(status().isOk());
        verify(auth).refresh("token");
    }
}
