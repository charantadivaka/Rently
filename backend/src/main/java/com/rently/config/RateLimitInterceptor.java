package com.rently.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.Map;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final Map<String, Bucket> cache = java.util.Collections.synchronizedMap(
        new java.util.LinkedHashMap<String, Bucket>(1000, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
                return size() > 10000;
            }
        });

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
        } else {
            return true;
        }

        // Do not trust raw X-Forwarded-For directly to prevent client IP spoofing
        String ip = request.getRemoteAddr();
        Bucket bucket = resolveBucket(endpointKey + ":" + ip, capacity);
        if (bucket.tryConsume(1)) {
            return true;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"status\":429,\"message\":\"Too many requests. Please try again later.\"}");
        return false;
    }
}
