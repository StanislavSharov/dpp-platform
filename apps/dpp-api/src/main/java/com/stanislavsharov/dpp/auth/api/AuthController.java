package com.stanislavsharov.dpp.auth.api;


import com.stanislavsharov.dpp.auth.api.dto.*;
import com.stanislavsharov.dpp.auth.application.AuthService;
import com.stanislavsharov.dpp.auth.application.EmailVerificationService;
import com.stanislavsharov.dpp.user.api.UserMapper;
import com.stanislavsharov.dpp.user.api.dto.UserResponse;
import com.stanislavsharov.dpp.user.domain.User;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserMapper userMapper;
    private final Duration accessTokenTtl;
    private final Duration refreshTokenTTL = Duration.ofDays(7);
    private final EmailVerificationService emailVerificationService;

    public  AuthController (AuthService authService, UserMapper userMapper,
                            @Value("${security.jwt.access-token-ttl}") Duration accessTokenTtl,
                            EmailVerificationService emailVerificationService) {
        this.authService = authService;
        this.userMapper = userMapper;
        this.accessTokenTtl = accessTokenTtl;
        this.emailVerificationService = emailVerificationService;
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Void> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        emailVerificationService.resendVerification(request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail (@Valid @RequestBody VerifyEmailRequest verifyEmailRequest) {

        emailVerificationService.verifyEmail(verifyEmailRequest.token());
        return ResponseEntity.noContent().build();

    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register (@Valid @RequestBody RegisterRequest registerRequest) {

        User user = authService.register(registerRequest.password(),registerRequest.email());

        UserResponse userResponse = userMapper.toResponse(user);

        return ResponseEntity.status(HttpStatus.CREATED).body(userResponse);

    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {
        LoginResult result = authService.login(
                request.email(),
                request.password()
        );

        ResponseCookie responseCookie = ResponseCookie.from("refresh_token", result.rawRefreshToken()).httpOnly(true).secure(true).path("/api/auth").maxAge(refreshTokenTTL).sameSite("Lax").build();


        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, responseCookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new AuthResponse(result.accessToken(), "Bearer", accessTokenTtl.toSeconds(),
                        userMapper.toAuthResponse(result.user()))
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = "refresh_token", required = false) String rawToken) {
        LoginResult result = authService.refresh(rawToken);
        ResponseCookie cookie = ResponseCookie.from("refresh_token", result.rawRefreshToken())
                .httpOnly(true).secure(true).path("/api/auth")
                .maxAge(refreshTokenTTL).sameSite("Lax").build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new AuthResponse(result.accessToken(), "Bearer", accessTokenTtl.toSeconds(),
                        userMapper.toAuthResponse(result.user())));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout (@CookieValue(name = "refresh_token", required = false) String rawToken) {

        if (rawToken != null && !rawToken.isBlank()) {
            authService.logout(rawToken);
        }

        ResponseCookie cookie = ResponseCookie.from("refresh_token", "")
                .httpOnly(true).secure(true).path("/api/auth")
                .maxAge(0).sameSite("Lax").build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();

    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll() {
        authService.logoutAll();
        ResponseCookie cookie = ResponseCookie.from("refresh_token", "")
                .httpOnly(true).secure(true).path("/api/auth")
                .maxAge(0).sameSite("Lax").build();
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }

}
