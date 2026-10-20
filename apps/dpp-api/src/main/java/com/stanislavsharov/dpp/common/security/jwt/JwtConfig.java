package com.stanislavsharov.dpp.common.security.jwt;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;

import java.io.IOException;
import java.io.InputStream;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

@Configuration
public class JwtConfig {

    @Bean
    public JwtDecoder jwtDecoder(
            RSAPublicKey rsaPublicKey,
            @Value("${security.jwt.issuer}") String issuer,
            @Value("${security.jwt.audience}") String audience
    ) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey(rsaPublicKey)
                .build();

        var validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new JwtAudienceValidator(audience)
        );

        decoder.setJwtValidator(validator);

        return decoder;
    }
    @Bean
    public JwtEncoder jwtEncoder(RSAPrivateKey rsaPrivateKey,RSAPublicKey rsaPublicKey) {
        return NimbusJwtEncoder.withKeyPair(rsaPublicKey, rsaPrivateKey)
                .build();
    }

    @Bean
    public RSAPrivateKey rsaPrivateKey(
            @Value("${security.jwt.private-key}") Resource resource
    ) throws IOException {

        try (InputStream inputStream = resource.getInputStream()) {
            return RsaKeyConverters.pkcs8().convert(inputStream);
        }
    }

    @Bean
    public RSAPublicKey rsaPublicKey ( @Value("${security.jwt.public-key}") Resource resource) throws  IOException {

        try (InputStream inputStream = resource.getInputStream()) {
            return RsaKeyConverters.x509().convert(inputStream);

        }

    }


}
