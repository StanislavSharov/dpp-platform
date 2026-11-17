package com.stanislavsharov.dpp.auth.application;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.stanislavsharov.dpp.auth.api.dto.LoginResult;
import com.stanislavsharov.dpp.auth.domain.EmailAlreadyRegisteredException;
import com.stanislavsharov.dpp.auth.domain.EmailNotVerifiedException;
import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.auth.domain.InvalidRegistrationException;
import com.stanislavsharov.dpp.refreshsession.application.RefreshTokenService;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import com.stanislavsharov.dpp.common.validation.PasswordPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.stanislavsharov.dpp.common.security.jwt.JwtTokenService;


import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final LoginRateLimiter loginRateLimiter;
    private final String dummyPasswordHash;
    private final EmailVerificationService emailVerificationService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtTokenService jwtTokenService, LoginRateLimiter loginRateLimiter,
                       EmailVerificationService emailVerificationService,
                       RefreshTokenService refreshTokenService) {
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.jwtTokenService = jwtTokenService;
        this.loginRateLimiter = loginRateLimiter;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
        this.emailVerificationService = emailVerificationService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public User register (String password, String email) {
        if (email == null || email.isBlank() || email.length() > 254) {
            throw new InvalidRegistrationException("A valid email is required");
        }
        if (!PasswordPolicy.isStrong(password)) {
            throw new InvalidRegistrationException(PasswordPolicy.MESSAGE);
        }
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);

        if(userRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }


        String hashedPassword = passwordEncoder.encode(password);



        User user = new User(normalizedEmail, hashedPassword);

        User savedUser = userRepository.save(user);
        emailVerificationService.issueToken(savedUser);
        return savedUser;
    }


    @Transactional
    public LoginResult refresh(String rawToken) {
        var result = refreshTokenService.refresh(rawToken);
        return new LoginResult(jwtTokenService.generateAccessToken(result.user().getId()),
                result.rawToken(), result.user());
    }

    @Transactional()
    public LoginResult login(String email, String rawPassword) {

        if (email == null || email.isBlank() || email.length() > 254) {
            throw new InvalidCredentialsException();
        }

        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        loginRateLimiter.checkAccount(normalizedEmail);
        if (!PasswordPolicy.isValidInput(rawPassword)) {
            throw new InvalidCredentialsException();
        }

        User user = userRepository.findByEmail(normalizedEmail)
                .orElse(null);

        boolean passwordValid = passwordEncoder.matches(
                rawPassword,
                user == null ? dummyPasswordHash : user.getPasswordHash()
        );

        if (user == null || !passwordValid) {
            throw new InvalidCredentialsException();
        }
        if (user.getEmailVerifiedAt() == null) {
            throw new EmailNotVerifiedException();
        }

        String rawToken = refreshTokenService.createRefreshToken(user);


        return new LoginResult(jwtTokenService.generateAccessToken(user.getId()), rawToken ,user);
    }

    @Transactional
    public void logout (String rawToken) {
        refreshTokenService.revokeRefreshToken(rawToken);
    }

    @Transactional
    public void logoutAll() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        UUID userId;
        try {
            userId = UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        refreshTokenService.revokeAllRefreshTokens(userId);
    }



}
