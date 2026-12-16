package com.rently.service;

import com.rently.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenRevocationServiceTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private SetOperations<String, String> setOps;

    @InjectMocks
    private TokenRevocationService tokenRevocationService;

    @Test
    void reuseDetectionRevokesAllUserSessions() {
        when(redisTemplate.delete("auth:refresh:active:jti-reused")).thenReturn(false);
        when(redisTemplate.hasKey("auth:refresh:used:jti-reused")).thenReturn(true);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(setOps.members("auth:refresh:user:7")).thenReturn(Set.of("jti-other"));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () ->
                tokenRevocationService.consumeRefreshTokenOrDetectReuse(7L, "jti-reused", 604_800_000L));

        assertTrue(ex.getMessage().contains("reuse detected"));
        verify(redisTemplate).delete("auth:refresh:active:jti-other");
        verify(redisTemplate).delete("auth:refresh:user:7");
    }
}
