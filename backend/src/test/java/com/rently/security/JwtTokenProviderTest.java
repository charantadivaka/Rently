package com.rently.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
        ReflectionTestUtils.setField(tokenProvider, "accessTokenExpiry", 900_000L);
        ReflectionTestUtils.setField(tokenProvider, "refreshTokenExpiry", 604_800_000L);
    }

    @Test
    void accessTokenShouldPassAccessValidationAndFailRefreshValidation() {
        String accessToken = tokenProvider.generateAccessTokenFromEmail("user@rently.com");

        assertTrue(tokenProvider.validateAccessToken(accessToken));
        assertFalse(tokenProvider.validateRefreshToken(accessToken));
        assertEquals("user@rently.com", tokenProvider.extractEmail(accessToken));
        assertNotNull(tokenProvider.extractJti(accessToken));
    }

    @Test
    void refreshTokenShouldPassRefreshValidationAndFailAccessValidation() {
        String refreshToken = tokenProvider.generateRefreshToken("user@rently.com");

        assertTrue(tokenProvider.validateRefreshToken(refreshToken));
        assertFalse(tokenProvider.validateAccessToken(refreshToken));
        assertEquals("user@rently.com", tokenProvider.extractEmail(refreshToken));
        assertNotNull(tokenProvider.extractJti(refreshToken));
    }

    @Test
    void validateConfigurationShouldRejectDevFallbackSecretOutsideDevProfile() {
        org.springframework.mock.env.MockEnvironment prodEnv = new org.springframework.mock.env.MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        ReflectionTestUtils.setField(tokenProvider, "environment", prodEnv);

        assertThrows(IllegalStateException.class, () -> tokenProvider.validateConfiguration());

        org.springframework.mock.env.MockEnvironment devEnv = new org.springframework.mock.env.MockEnvironment();
        devEnv.setActiveProfiles("dev");
        ReflectionTestUtils.setField(tokenProvider, "environment", devEnv);

        assertDoesNotThrow(() -> tokenProvider.validateConfiguration());
    }
}
