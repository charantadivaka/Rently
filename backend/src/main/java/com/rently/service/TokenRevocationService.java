package com.rently.service;

import com.rently.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;

/**
 * Manages Redis-backed refresh token rotation, reuse detection, and access token logout revocation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenRevocationService {

    private static final String ACTIVE_REFRESH_PREFIX = "auth:refresh:active:";
    private static final String USED_REFRESH_PREFIX = "auth:refresh:used:";
    private static final String USER_REFRESH_SET_PREFIX = "auth:refresh:user:";
    private static final String REVOKED_ACCESS_PREFIX = "auth:access:revoked:";

    private final StringRedisTemplate redisTemplate;

    public void registerRefreshToken(Long userId, String jti, long ttlMs) {
        if (userId == null || jti == null || jti.isBlank() || ttlMs <= 0) {
            return;
        }
        try {
            Duration ttl = Duration.ofMillis(ttlMs);
            redisTemplate.opsForValue().set(ACTIVE_REFRESH_PREFIX + jti, String.valueOf(userId), ttl);
            String userKey = USER_REFRESH_SET_PREFIX + userId;
            redisTemplate.opsForSet().add(userKey, jti);
            redisTemplate.expire(userKey, ttl);
        } catch (Exception ex) {
            log.warn("Redis unavailable while registering refresh token {}: {}", jti, ex.getMessage());
        }
    }

    public void consumeRefreshTokenOrDetectReuse(Long userId, String jti, long ttlMs) {
        if (userId == null || jti == null || jti.isBlank()) {
            throw new UnauthorizedException("Invalid refresh token identifier");
        }
        try {
            Boolean wasActive = redisTemplate.delete(ACTIVE_REFRESH_PREFIX + jti);
            if (Boolean.TRUE.equals(wasActive)) {
                redisTemplate.opsForSet().remove(USER_REFRESH_SET_PREFIX + userId, jti);
                long markTtl = Math.max(ttlMs, 60_000L);
                redisTemplate.opsForValue().set(USED_REFRESH_PREFIX + jti, String.valueOf(userId), Duration.ofMillis(markTtl));
                return;
            }

            if (Boolean.TRUE.equals(redisTemplate.hasKey(USED_REFRESH_PREFIX + jti))) {
                log.warn("SECURITY: Refresh token reuse detected for user {} (jti={}); revoking all sessions", userId, jti);
                revokeAllUserRefreshTokens(userId);
                throw new UnauthorizedException("Refresh token reuse detected. Please log in again.");
            }

            throw new UnauthorizedException("Refresh token has been revoked or expired");
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Redis unavailable during refresh token rotation check for user {}: {}", userId, ex.getMessage());
        }
    }

    public void revokeRefreshToken(Long userId, String jti) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        try {
            redisTemplate.delete(ACTIVE_REFRESH_PREFIX + jti);
            if (userId != null) {
                redisTemplate.opsForSet().remove(USER_REFRESH_SET_PREFIX + userId, jti);
            }
        } catch (Exception ex) {
            log.warn("Redis unavailable while revoking refresh token {}: {}", jti, ex.getMessage());
        }
    }

    public void revokeAllUserRefreshTokens(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            String userKey = USER_REFRESH_SET_PREFIX + userId;
            Set<String> jtis = redisTemplate.opsForSet().members(userKey);
            if (jtis != null) {
                for (String activeJti : jtis) {
                    redisTemplate.delete(ACTIVE_REFRESH_PREFIX + activeJti);
                }
            }
            redisTemplate.delete(userKey);
        } catch (Exception ex) {
            log.warn("Redis unavailable while revoking all refresh tokens for user {}: {}", userId, ex.getMessage());
        }
    }

    public void revokeAccessToken(String jti, long remainingTtlMs) {
        if (jti == null || jti.isBlank() || remainingTtlMs <= 0) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(REVOKED_ACCESS_PREFIX + jti, "1", Duration.ofMillis(remainingTtlMs));
        } catch (Exception ex) {
            log.warn("Redis unavailable while revoking access token {}: {}", jti, ex.getMessage());
        }
    }

    public boolean isAccessTokenRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(REVOKED_ACCESS_PREFIX + jti));
        } catch (Exception ex) {
            log.warn("Redis unavailable while checking revoked access token {}: {}", jti, ex.getMessage());
            return false;
        }
    }
}
