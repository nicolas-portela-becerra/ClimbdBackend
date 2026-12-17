package com.climbingapp.application.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.climbingapp.domain.repository.OneTimeTokenRepository.Purpose;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

@ExtendWith(MockitoExtension.class)
class OneTimeTokenRepositoryImplTest {

    private static final String COOLDOWN_KEY = "ott_cd:RESET_PASSWORD:1";

    @Mock private StringRedisTemplate redisTemplate;

    @Mock private ValueOperations<String, String> ops;

    @InjectMocks private OneTimeTokenRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
    }

    @Test
    void issueStoresOnlyTheHashAndKillsThePreviousLink() {
        when(ops.setIfAbsent(COOLDOWN_KEY, "1", Duration.ofSeconds(60))).thenReturn(true);
        when(ops.get("ott_user:RESET_PASSWORD:1")).thenReturn("ott:RESET_PASSWORD:old");

        String token = repository.issue(1, Purpose.RESET_PASSWORD);

        assertEquals(43, token.length());
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(ops).set(key.capture(), eq("1"), eq(Duration.ofMinutes(30)));
        assertTrue(key.getValue().matches("ott:RESET_PASSWORD:[0-9a-f]{64}"));
        assertFalse(key.getValue().contains(token));
        verify(redisTemplate).delete("ott:RESET_PASSWORD:old");

        // The issued token leads back to the stored key
        when(ops.getAndDelete(key.getValue())).thenReturn("1");
        assertEquals(1, repository.consume(token, Purpose.RESET_PASSWORD));
    }

    @Test
    void issueDuringTheCooldownWritesNothing() {
        when(ops.setIfAbsent(eq(COOLDOWN_KEY), any(), any(Duration.class))).thenReturn(false);

        assertNull(repository.issue(1, Purpose.RESET_PASSWORD));

        verifyNoMoreInteractions(ops);
    }

    @Test
    void consumeOfAnUnknownTokenIsNull() {
        when(ops.getAndDelete(startsWith("ott:ACTIVATE_ACCOUNT:"))).thenReturn(null);

        assertNull(repository.consume("nope", Purpose.ACTIVATE_ACCOUNT));
    }
}
