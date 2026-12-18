package com.climbingapp.application.repository;

import com.climbingapp.domain.repository.OneTimeTokenRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import org.springframework.security.crypto.keygen.StringKeyGenerator;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

@Repository
public class OneTimeTokenRepositoryImpl implements OneTimeTokenRepository {

    /** Per user, so nobody can flood an inbox by changing IP. */
    private static final Duration COOLDOWN = Duration.ofSeconds(60);

    private static final StringKeyGenerator TOKEN_GENERATOR =
            new Base64StringKeyGenerator(Base64.getUrlEncoder().withoutPadding(), 32);

    @Autowired private StringRedisTemplate redisTemplate;

    @Override
    public String issue(int userId, Purpose purpose) {
        ValueOperations<String, String> ops = redisTemplate.opsForValue();
        String owner = purpose + ":" + userId;
        if (!Boolean.TRUE.equals(ops.setIfAbsent("ott_cd:" + owner, "1", COOLDOWN))) {
            return null;
        }
        String token = TOKEN_GENERATOR.generateKey();
        String key = tokenKey(token, purpose);
        // Only the newest link works
        String previousKey = ops.get("ott_user:" + owner);
        if (previousKey != null) {
            redisTemplate.delete(previousKey);
        }
        ops.set("ott_user:" + owner, key, purpose.ttl);
        ops.set(key, String.valueOf(userId), purpose.ttl);
        return token;
    }

    @Override
    public Integer consume(String token, Purpose purpose) {
        String userId = redisTemplate.opsForValue().getAndDelete(tokenKey(token, purpose));
        return userId == null ? null : Integer.valueOf(userId);
    }

    private static String tokenKey(String token, Purpose purpose) {
        try {
            byte[] hash =
                    MessageDigest.getInstance("SHA-256")
                            .digest(token.getBytes(StandardCharsets.UTF_8));
            return "ott:" + purpose + ":" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
