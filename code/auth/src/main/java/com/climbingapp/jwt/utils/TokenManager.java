package com.climbingapp.jwt.utils;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

@Component
public class TokenManager {

    public static final long ACCESS_TOKEN_VALIDITY = 15 * 60L;
    public static final long REFRESH_TOKEN_VALIDITY = 30L * 24 * 60 * 60L;

    public static final String ISSUER = "climbing-app";
    public static final String TYPE_CLAIM = "type";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";
    public static final String FAMILY_CLAIM = "fam";

    private final MacAlgorithm algorithm;
    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    public TokenManager(@Value("${spring.application.secret}") String secret) {
        byte[] keyBytes = Base64.getDecoder().decode(secret);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("The JWT secret must be at least 256 bits");
        }
        algorithm =
                keyBytes.length >= 64
                        ? MacAlgorithm.HS512
                        : keyBytes.length >= 48 ? MacAlgorithm.HS384 : MacAlgorithm.HS256;
        SecretKey key = new SecretKeySpec(keyBytes, algorithm.getName());
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(algorithm).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
    }

    public String generateAccessToken(UserDetails userDetails) {
        return encode(
                baseClaims(userDetails, ACCESS_TOKEN_VALIDITY)
                        .claim(TYPE_CLAIM, TYPE_ACCESS)
                        .build());
    }

    public String generateRefreshToken(UserDetails userDetails, String jti, String familyId) {
        return encode(
                baseClaims(userDetails, REFRESH_TOKEN_VALIDITY)
                        .id(jti)
                        .claim(TYPE_CLAIM, TYPE_REFRESH)
                        .claim(FAMILY_CLAIM, familyId)
                        .build());
    }

    /** Checks signature, issuer and expiry. Does not check the token type. */
    public Jwt getPayload(String token) throws JwtException {
        return decoder.decode(token);
    }

    /** The decoder of the security chain: a refresh token must never authenticate a request. */
    public Jwt decodeAccessToken(String token) throws JwtException {
        Jwt jwt = getPayload(token);
        if (!TYPE_ACCESS.equals(jwt.getClaimAsString(TYPE_CLAIM))) {
            throw new BadJwtException("Not an access token");
        }
        return jwt;
    }

    public boolean validateRefreshToken(Jwt jwt, UserDetails userDetails) {
        return TYPE_REFRESH.equals(jwt.getClaimAsString(TYPE_CLAIM))
                && Objects.equals(jwt.getSubject(), userDetails.getUsername());
    }

    private static JwtClaimsSet.Builder baseClaims(UserDetails userDetails, long validitySeconds) {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .subject(userDetails.getUsername())
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(validitySeconds));
    }

    private String encode(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(algorithm).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
