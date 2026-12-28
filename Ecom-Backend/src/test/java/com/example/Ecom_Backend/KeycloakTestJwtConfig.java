package com.example.Ecom_Backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@TestConfiguration
public class KeycloakTestJwtConfig {

    @Bean
    @Primary
    public JwtDecoder testJwtDecoder() {
        return KeycloakTestTokens.buildTestDecoder();
    }
}
