package com.rently.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

@Slf4j
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate redisTemplate;

    private final Map<String, Bucket> cache = java.util.Collections.synchronizedMap(
        new java.util.LinkedHashMap<String, Bucket>(1000, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
                return size() > 10000;
            }
        });

    public RateLimitInterceptor() {
        this.redisTemplate = null;
    }

    public RateLimitInterceptor(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Autowired
    public RateLimitInterceptor(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisTemplate = redisProvider != null ? redisProvider.getIfAvailable() : null;
    }

    private Bucket resolveBucket(String key, int capacity) {
        return cache.computeIfAbsent(key, k -> newBucket(capacity));
    }

    private Bucket newBucket(int capacity) {
        Bandwidth limit = Bandwidth.builder().capacity(capacity).refillGreedy(capacity, Duration.ofMinutes(1)).build();
        return Bucket.builder().addLimit(limit).build();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        int capacity;
        String endpointKey;
        if (uri.endsWith("/v1/auth/login")) {
            endpointKey = "login";
            capacity = 5;
        } else if (uri.endsWith("/v1/auth/register")) {
            endpointKey = "register";
            capacity = 10;
        } else if (uri.endsWith("/v1/auth/refresh")) {
            endpointKey = "refresh";
            capacity = 20;
        } else if (uri.endsWith("/v1/tracking/sos")) {
            endpointKey = "sos";
            capacity = 5;
        } else if (uri.contains("/v1/payments/")) {
            endpointKey = "payments";
            capacity = 15;
        } else {
            return true;
        }

        String clientKey = resolveClientKey(request, endpointKey);
        if (redisTemplate != null) {
            Boolean redisAllowed = tryRedisConsume(endpointKey, clientKey, capacity);
            if (redisAllowed != null) {
                if (redisAllowed) {
                    return true;
                }
                rejectTooManyRequests(response);
                return false;
            }
        }

        Bucket bucket = resolveBucket(endpointKey + ":" + clientKey, capacity);
        if (bucket.tryConsume(1)) {
            return true;
        }

        rejectTooManyRequests(response);
        return false;
    }

    private String resolveClientKey(HttpServletRequest request, String endpointKey) {
        // Relies on request.getRemoteAddr() (sanitized by ForwardedHeaderFilter when configured), never raw X-Forwarded-For
        if (("sos".equals(endpointKey) || "payments".equals(endpointKey))
                && request.getUserPrincipal() != null
                && request.getUserPrincipal().getName() != null
                && !request.getUserPrincipal().getName().isBlank()) {
            return request.getUserPrincipal().getName();
        }
        return request.getRemoteAddr();
    }

    private Boolean tryRedisConsume(String endpointKey, String clientKey, int capacity) {
        try {
            long window = System.currentTimeMillis() / 60_000L;
            String redisKey = "rl:" + endpointKey + ":" + clientKey + ":" + window;
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count == null) {
                return null;
            }
            if (count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofSeconds(65));
            }
            return count <= capacity;
        } catch (Exception ex) {
            log.warn("Redis unavailable for rate limiting {}; falling back to local bucket: {}",
                    endpointKey, ex.getMessage());
            return null;
        }
    }

    private void rejectTooManyRequests(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"status\":429,\"message\":\"Too many requests. Please try again later.\"}");
    }
}
