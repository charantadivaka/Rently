package com.rently.config;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RateLimitInterceptorTest {

    @Test
    void loginRateLimitCannotBeBypassedWithSpoofedXForwardedFor() throws Exception {
        RateLimitInterceptor interceptor = new RateLimitInterceptor();

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            req.setRemoteAddr("10.0.0.1");
            req.addHeader("X-Forwarded-For", "192.168.1." + i);
            MockHttpServletResponse res = new MockHttpServletResponse();
            assertTrue(interceptor.preHandle(req, res, new Object()));
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        blockedReq.setRemoteAddr("10.0.0.1");
        blockedReq.addHeader("X-Forwarded-For", "203.0.113.99");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(blockedReq, blockedRes, new Object()));
        assertEquals(429, blockedRes.getStatus());
    }

    @Test
    @SuppressWarnings("unchecked")
    void sosRateLimitUsesRedisAndFallsBackToLocalBucketWhenRedisDown() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenReturn(1L, 6L).thenThrow(new RedisConnectionFailureException("Redis down"));

        RateLimitInterceptor interceptor = new RateLimitInterceptor(redisTemplate);

        MockHttpServletRequest allowedReq = new MockHttpServletRequest("POST", "/api/v1/tracking/sos");
        allowedReq.setUserPrincipal(() -> "renter@test.com");
        assertTrue(interceptor.preHandle(allowedReq, new MockHttpServletResponse(), new Object()));
        verify(redisTemplate, times(1)).expire(anyString(), eq(Duration.ofSeconds(65)));

        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(allowedReq, blockedRes, new Object()));
        assertEquals(429, blockedRes.getStatus());

        // Fallback when Redis fails should still allow up to local bucket capacity (5) then block on 6th
        for (int i = 0; i < 5; i++) {
            assertTrue(interceptor.preHandle(allowedReq, new MockHttpServletResponse(), new Object()));
        }
        MockHttpServletResponse localBlockedRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(allowedReq, localBlockedRes, new Object()));
        assertEquals(429, localBlockedRes.getStatus());
    }

    @Test
    void paymentEndpointsAreRateLimited() throws Exception {
        RateLimitInterceptor interceptor = new RateLimitInterceptor();

        for (int i = 0; i < 15; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/payments/order");
            req.setUserPrincipal(() -> "payer@test.com");
            assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/v1/payments/verify");
        blockedReq.setUserPrincipal(() -> "payer@test.com");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(blockedReq, blockedRes, new Object()));
        assertEquals(429, blockedRes.getStatus());
    }
}
