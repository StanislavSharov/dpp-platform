package com.stanislavsharov.dpp.refreshsession.application;

import com.stanislavsharov.dpp.refreshsession.domain.RefreshSession;
import com.stanislavsharov.dpp.refreshsession.persistence.RefreshSessionRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import jakarta.persistence.LockModeType;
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
import java.util.Optional;
import java.util.UUID;

import static org.hibernate.LockMode.PESSIMISTIC_WRITE;

//
//Алгоритм:
//        1. Згенерувати криптографічно випадковий Refresh Token.
//        2. Обчислити SHA-256 від оригінального токена.
//        3. Визначити expiresAt, додавши 7 днів до поточного часу.
//        4. Створити RefreshSession(user, tokenHash, expiresAt).
//        5. Зберегти сесію через Repository.
//        6. Повернути оригінальний токен.
@Service
public class RefreshTokenService {
    private final RefreshSessionRepository refreshSessionRepository;
    private final Duration refreshTokenTTL = Duration.ofDays(7);
    private final SecureRandom secureRandom = new SecureRandom();
    private final UserRepository userRepository;


    public RefreshTokenService (RefreshSessionRepository refreshSessionRepository, UserRepository userRepository) {
        this.refreshSessionRepository = refreshSessionRepository;
        this.userRepository = userRepository;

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
    @Transactional(LockModeType.PESSIMISTIC_WRITE)
    public RefreshResult refresh (String rawToken){
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Raw token is not available");
        }
        String hashedToken = hashToken(rawToken);
        Optional<RefreshSession> refreshSession = refreshSessionRepository.findRefreshSessionByTokenHash(hashedToken)
                .orElseThrow(()-> new RuntimeException("No refresh session found"));

        if (refreshSession.isEmpty()){
            throw new RuntimeException("No refresh session found");
        }

        UUID userId = refreshSession.get().getId();
        User user = userRepository.findById(userId).orElseThrow(()-> new RuntimeException("No user found"));


        RefreshResult result = new RefreshResult(user,createRefreshToken(user));


        return result;

    }

}
