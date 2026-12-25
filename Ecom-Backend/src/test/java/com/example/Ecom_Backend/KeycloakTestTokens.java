package com.example.Ecom_Backend;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

public final class KeycloakTestTokens {

    public static final String TEST_ISSUER = "http://localhost:8081/realms/ecom";
    public static final String WRONG_ISSUER = "http://wrong-issuer.local/realms/ecom";

    private static final KeyPair PRIMARY_KEY_PAIR = generateRsaKeyPair();
    private static final KeyPair OTHER_KEY_PAIR = generateRsaKeyPair();

    private KeycloakTestTokens() {
    }

    private static KeyPair generateRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA key generation failed", ex);
        }
    }

    public static RSAPublicKey publicKey() {
        return (RSAPublicKey) PRIMARY_KEY_PAIR.getPublic();
    }

    public static JwtDecoder buildTestDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(TEST_ISSUER));
        return decoder;
    }

    public static String adminToken() {
        return adminToken("admin-sub-1", "admin@ecom.local");
    }

    public static String adminToken(String sub, String email) {
        return tokenWithRoles(sub, email, List.of("ADMIN", "USER", "default-roles-ecom", "offline_access"));
    }

    public static String userToken(String email) {
        return tokenWithRoles("sub-" + email, email, List.of("USER", "default-roles-ecom", "offline_access"));
    }

    public static String userToken(String sub, String email) {
        return tokenWithRoles(sub, email, List.of("USER", "default-roles-ecom", "offline_access"));
    }

    public static String tokenWithRoles(String sub, String email, List<String> roles) {
        return tokenWithClaims(sub, email, email, true, roles);
    }

    public static String tokenWithClaims(
            String sub,
            String email,
            String displayName,
            boolean emailVerified,
            List<String> roles
    ) {
        Instant now = Instant.now();
        return mintToken(
                TEST_ISSUER,
                sub,
                email,
                displayName,
                emailVerified,
                now,
                now.plusSeconds(300),
                roles,
                (RSAPrivateKey) PRIMARY_KEY_PAIR.getPrivate()
        );
    }

    public static String tokenWithoutRealmAccess(String sub, String email) {
        Instant now = Instant.now();
        return mintToken(
                TEST_ISSUER,
                sub,
                email,
                email,
                true,
                now,
                now.plusSeconds(300),
                null,
                (RSAPrivateKey) PRIMARY_KEY_PAIR.getPrivate()
        );
    }

    public static String expiredToken(String sub, String email, List<String> roles) {
        Instant past = Instant.now().minusSeconds(300);
        return mintToken(
                TEST_ISSUER,
                sub,
                email,
                email,
                true,
                past.minusSeconds(300),
                past,
                roles,
                (RSAPrivateKey) PRIMARY_KEY_PAIR.getPrivate()
        );
    }

    public static String wrongIssuerToken(String sub, String email, List<String> roles) {
        Instant now = Instant.now();
        return mintToken(
                WRONG_ISSUER,
                sub,
                email,
                email,
                true,
                now,
                now.plusSeconds(300),
                roles,
                (RSAPrivateKey) PRIMARY_KEY_PAIR.getPrivate()
        );
    }

    public static String signedWithOtherKey(String sub, String email, List<String> roles) {
        Instant now = Instant.now();
        return mintToken(
                TEST_ISSUER,
                sub,
                email,
                email,
                true,
                now,
                now.plusSeconds(300),
                roles,
                (RSAPrivateKey) OTHER_KEY_PAIR.getPrivate()
        );
    }

    private static String mintToken(
            String issuer,
            String sub,
            String email,
            String displayName,
            boolean emailVerified,
            Instant issuedAt,
            Instant expiresAt,
            List<String> roles,
            RSAPrivateKey signingKey
    ) {
        try {
            JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                    .issuer(issuer)
                    .subject(sub)
                    .claim("email_verified", emailVerified)
                    .issueTime(Date.from(issuedAt))
                    .expirationTime(Date.from(expiresAt));

            if (email != null) {
                builder.claim("email", email);
                builder.claim("preferred_username", email);
            } else if (displayName != null) {
                builder.claim("preferred_username", displayName);
            }

            if (displayName != null) {
                builder.claim("name", displayName);
            }

            if (roles != null) {
                builder.claim("realm_access", Map.of("roles", roles));
            }

            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .type(JOSEObjectType.JWT)
                    .build();
            SignedJWT signedJwt = new SignedJWT(header, builder.build());
            JWSSigner signer = new RSASSASigner(signingKey);
            signedJwt.sign(signer);
            return signedJwt.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign test JWT", ex);
        }
    }
}
