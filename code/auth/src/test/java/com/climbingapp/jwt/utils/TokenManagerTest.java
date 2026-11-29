package com.climbingapp.jwt.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

class TokenManagerTest {

    private static final String SECRET = secretOfLength(32);

    private TokenManager tokenManager;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        tokenManager = new TokenManager(SECRET);
        userDetails =
                new User("user@test.com", "hash", List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @Test
    void accessTokenIsAcceptedBySecurityChainDecoder() {
        String token = tokenManager.generateAccessToken(userDetails);
        Jwt jwt = tokenManager.decodeAccessToken(token);
        assertEquals("user@test.com", jwt.getSubject());
    }

    @Test
    void refreshTokenIsRejectedAsAccessToken() {
        // Regression: token-type confusion — a long-lived refresh token must never
        // authenticate a request as an access token
        String refreshToken = tokenManager.generateRefreshToken(userDetails, "jti-1", "fam-1");
        assertThrows(JwtException.class, () -> tokenManager.decodeAccessToken(refreshToken));
    }

    @Test
    void refreshTokenIsValidForSameUser() {
        Jwt jwt =
                tokenManager.getPayload(
                        tokenManager.generateRefreshToken(userDetails, "jti-1", "fam-1"));
        assertTrue(tokenManager.validateRefreshToken(jwt, userDetails));
        assertEquals("jti-1", jwt.getId());
        assertEquals("fam-1", jwt.getClaimAsString(TokenManager.FAMILY_CLAIM));
    }

    @Test
    void accessTokenIsRejectedAsRefreshToken() {
        String accessToken = tokenManager.generateAccessToken(userDetails);
        assertFalse(
                tokenManager.validateRefreshToken(
                        tokenManager.getPayload(accessToken), userDetails));
    }

    @Test
    void refreshTokenIsRejectedForDifferentUser() {
        Jwt jwt =
                tokenManager.getPayload(
                        tokenManager.generateRefreshToken(userDetails, "jti-1", "fam-1"));
        UserDetails other = new User("other@test.com", "hash", List.of());
        assertFalse(tokenManager.validateRefreshToken(jwt, other));
    }

    @Test
    void tokenWithoutIssuerIsRejected() {
        Instant now = Instant.now();
        String foreignToken =
                sign(
                        JwtClaimsSet.builder()
                                .subject("user@test.com")
                                .claim(TokenManager.TYPE_CLAIM, TokenManager.TYPE_ACCESS)
                                .issuedAt(now)
                                .expiresAt(now.plusSeconds(60))
                                .build());
        assertThrows(JwtException.class, () -> tokenManager.getPayload(foreignToken));
    }

    @Test
    void expiredTokenIsRejected() {
        // Expired beyond the decoder's 60 seconds of allowed clock difference
        Instant now = Instant.now();
        String expired =
                sign(
                        JwtClaimsSet.builder()
                                .subject("user@test.com")
                                .issuer(TokenManager.ISSUER)
                                .claim(TokenManager.TYPE_CLAIM, TokenManager.TYPE_ACCESS)
                                .issuedAt(now.minusSeconds(600))
                                .expiresAt(now.minusSeconds(300))
                                .build());
        assertThrows(JwtException.class, () -> tokenManager.getPayload(expired));
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = tokenManager.generateAccessToken(userDetails);
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertThrows(JwtException.class, () -> tokenManager.getPayload(tampered));
    }

    @Test
    void tooShortSecretFailsAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new TokenManager(secretOfLength(16)));
    }

    /** Signs with the test secret, for tokens TokenManager itself would never build. */
    private static String sign(JwtClaimsSet claims) {
        SecretKeySpec key = new SecretKeySpec(Base64.getDecoder().decode(SECRET), "HmacSHA256");
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(
                        JwtEncoderParameters.from(
                                JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String secretOfLength(int bytes) {
        byte[] key = new byte[bytes];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
