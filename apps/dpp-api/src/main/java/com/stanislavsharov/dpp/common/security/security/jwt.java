package com.stanislavsharov.dpp.common.security.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;


@Configuration
public class jwt {
    @Bean
    public JwtEncoder jwtEncoder() {
    };

    @Bean
    public JwtDecoder jwtDecoder() {
    };
}
