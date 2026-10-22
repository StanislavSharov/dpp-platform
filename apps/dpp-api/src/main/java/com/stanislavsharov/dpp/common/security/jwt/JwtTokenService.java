package com.stanislavsharov.dpp.common.security.jwt;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    @Value("${security.jwt.issuer}") String issuer;
    @Value("${security.jwt.audience}") String audience;
    private final Duration accessTokenTtl;

    public JwtTokenService(
            JwtEncoder jwtEncoder,
            @Value("${security.jwt.issuer}") String issuer,
            @Value("${security.jwt.audience}") String audience,
            @Value("${security.jwt.access-token-ttl}") Duration accessTokenTtl
    ) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.audience = audience;
        this.accessTokenTtl = accessTokenTtl;
    }


    public String generateAccessToken(UUID userId) {
        requireId(userId, "userId");

        // 1. Get current time

        Instant now = Instant.now();
        Instant expiredAt = now.plus(accessTokenTtl);
        // 2. Create JWT claims
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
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
