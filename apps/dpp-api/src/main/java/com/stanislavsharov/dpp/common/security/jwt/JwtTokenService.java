package com.stanislavsharov.dpp.common.security.jwt;


import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;

    public JwtTokenService (JwtEncoder jwtEncoder) {
        this.jwtEncoder = jwtEncoder;
    }


    public String generateAccessToken(UUID userId) {

        // 1. Get current time

        Instant now = Instant.now();
        Instant expiredAt = now.plus(15, ChronoUnit.MINUTES);
        // 2. Create JWT claims
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("dpp-platform")
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(expiredAt)
                // .claim("scope", "ROLE_USER")
                .build();
        // 3. Create signing header
        JwsHeader jwsHeader = JwsHeader.with(SignatureAlgorithm.RS256).build();
        // 4. Encode JWT
        JwtEncoderParameters parameters = JwtEncoderParameters.from(jwsHeader, claims);

        // 5. Return token string

        return jwtEncoder.encode(parameters).getTokenValue();
    }
}
