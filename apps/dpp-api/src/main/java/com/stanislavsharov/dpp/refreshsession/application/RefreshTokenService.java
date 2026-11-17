package com.stanislavsharov.dpp.refreshsession.application;

import com.stanislavsharov.dpp.refreshsession.domain.RefreshSession;
import com.stanislavsharov.dpp.refreshsession.persistence.RefreshSessionRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class RefreshTokenService {
    private final UserRepository users;
    private final RefreshSessionRepository refreshSessionRepository;
    private final Duration refreshTokenTTL = Duration.ofDays(7);
    private final SecureRandom secureRandom = new SecureRandom();


    public RefreshTokenService (RefreshSessionRepository refreshSessionRepository,
                                UserRepository users) {
        this.refreshSessionRepository = refreshSessionRepository;
        this.users = users;
    }

    private String generateRawToken(){
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Raw token is not available");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashedToken = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashedToken);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }

    }

    @Transactional
    public String createRefreshToken(User user){
       String rawToken = generateRawToken();

       String hashedToken =  hashToken(rawToken);
       Instant now = Instant.now();
       Instant expiresAt = now.plusSeconds(refreshTokenTTL.toSeconds());

        RefreshSession refreshSession = new RefreshSession(user, hashedToken, expiresAt);

        refreshSessionRepository.save(refreshSession);

        return rawToken;
    }
    @Transactional
    public RefreshResult refresh (String rawToken){
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        String hashedToken = hashToken(rawToken);
        RefreshSession refreshSession = refreshSessionRepository.findRefreshSessionByTokenHash(hashedToken)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        Instant now = Instant.now();
        if (!refreshSession.isActive(now)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        User user = refreshSession.getUser();
        if (user.getEmailVerifiedAt() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }

        refreshSession.revoke(now);
        return new RefreshResult(user, createRefreshToken(user));
    }
    @Transactional
    public void revokeRefreshToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        String hashedToken = hashToken(rawToken);
        RefreshSession refreshSession = refreshSessionRepository.findRefreshSessionByTokenHash(hashedToken)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        Instant now = Instant.now();

        refreshSession.revoke(now);
    }

    @Transactional
    public void revokeAllRefreshTokens(UUID userId) {
        requireId(userId, "userId");
        lockUser(userId);
        refreshSessionRepository.revokeAllByUserId(userId, Instant.now());
    }

    private void lockUser(UUID userId) {
        users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

}
