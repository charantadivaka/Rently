package com.rently.service;

import com.rently.dto.auth.AuthResponse;
import com.rently.dto.auth.LoginRequest;
import com.rently.dto.auth.RefreshTokenRequest;
import com.rently.dto.auth.RegisterRequest;
import com.rently.exception.BusinessException;
import com.rently.exception.UnauthorizedException;
import com.rently.model.User;
import com.rently.model.enums.UserRole;
import com.rently.repository.UserRepository;
import com.rently.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authManager;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private TokenRevocationService tokenRevocationService;

    @InjectMocks
    private AuthService authService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .name("John Doe")
                .email("john@example.com")
                .phone("1234567890")
                .role(UserRole.RENTER)
                .passwordHash("hashedpassword")
                .build();
    }

    @Test
    void testRegisterSuccess() {
        RegisterRequest req = new RegisterRequest();
        req.setName("John Doe");
        req.setEmail("john@example.com");
        req.setPhone("1234567890");
        req.setPassword("password123");
        req.setRole("RENTER");

        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByPhone(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashedpassword");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(tokenProvider.generateAccessTokenFromEmail("john@example.com")).thenReturn("reg_access_token");
        when(tokenProvider.generateRefreshToken("john@example.com")).thenReturn("reg_refresh_token");

        AuthResponse response = authService.register(req);

        assertNotNull(response);
        assertEquals("john@example.com", response.getUser().getEmail());
        assertEquals("reg_access_token", response.getAccessToken());
        assertEquals("reg_refresh_token", response.getRefreshToken());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    void testRegisterEmailAlreadyExists() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("john@example.com");
        req.setPhone("1234567890");

        when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

        BusinessException exception = assertThrows(BusinessException.class, () -> authService.register(req));
        assertTrue(exception.getMessage().contains("Email already registered"));
    }

    @Test
    void testLoginSuccess() {
        LoginRequest req = new LoginRequest();
        req.setEmail("john@example.com");
        req.setPassword("password123");

        Authentication auth = mock(Authentication.class);
        when(authManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(testUser));
        when(tokenProvider.generateAccessToken(auth)).thenReturn("mock_access_token");
        when(tokenProvider.generateRefreshToken("john@example.com")).thenReturn("mock_refresh_token");

        AuthResponse response = authService.login(req);

        assertNotNull(response);
        assertEquals("mock_access_token", response.getAccessToken());
        assertEquals("mock_refresh_token", response.getRefreshToken());
    }

    @Test
    void testRefreshRejectsDisabledAccount() {
        testUser.setActive(false);
        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("valid_refresh");

        when(tokenProvider.validateRefreshToken("valid_refresh")).thenReturn(true);
        when(tokenProvider.extractEmail("valid_refresh")).thenReturn("john@example.com");
        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(testUser));

        assertThrows(UnauthorizedException.class, () -> authService.refresh(req));
        verify(tokenProvider, never()).generateAccessTokenFromEmail(anyString());
    }

    @Test
    void testRefreshRotatesTokensAndConsumesOldJti() {
        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("old_refresh");

        when(tokenProvider.validateRefreshToken("old_refresh")).thenReturn(true);
        when(tokenProvider.extractEmail("old_refresh")).thenReturn("john@example.com");
        when(tokenProvider.extractJti("old_refresh")).thenReturn("jti-old");
        when(tokenProvider.getRefreshTokenExpiry()).thenReturn(604_800_000L);
        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(testUser));
        when(tokenProvider.generateAccessTokenFromEmail("john@example.com")).thenReturn("new_access");
        when(tokenProvider.generateRefreshToken("john@example.com")).thenReturn("new_refresh");
        when(tokenProvider.extractJti("new_refresh")).thenReturn("jti-new");

        AuthResponse resp = authService.refresh(req);

        assertEquals("new_access", resp.getAccessToken());
        assertEquals("new_refresh", resp.getRefreshToken());
        verify(tokenRevocationService).consumeRefreshTokenOrDetectReuse(1L, "jti-old", 604_800_000L);
        verify(tokenRevocationService).registerRefreshToken(1L, "jti-new", 604_800_000L);
    }

    @Test
    void testLogoutRevokesBothAccessAndRefreshTokens() {
        when(tokenProvider.validateAccessToken("acc")).thenReturn(true);
        when(tokenProvider.extractJti("acc")).thenReturn("jti-acc");
        when(tokenProvider.extractExpiration("acc")).thenReturn(new Date(System.currentTimeMillis() + 60_000L));
        when(tokenProvider.validateRefreshToken("ref")).thenReturn(true);
        when(tokenProvider.extractEmail("ref")).thenReturn("john@example.com");
        when(tokenProvider.extractJti("ref")).thenReturn("jti-ref");
        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(testUser));

        authService.logout("acc", "ref");

        verify(tokenRevocationService).revokeAccessToken(eq("jti-acc"), anyLong());
        verify(tokenRevocationService).revokeRefreshToken(1L, "jti-ref");
    }
}
