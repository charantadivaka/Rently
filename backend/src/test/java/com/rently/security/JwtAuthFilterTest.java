package com.rently.security;

import com.rently.service.TokenRevocationService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock private JwtTokenProvider tokenProvider;
    @Mock private UserDetailsServiceImpl userDetailsService;
    @Mock private TokenRevocationService tokenRevocationService;
    @Mock private FilterChain filterChain;

    @InjectMocks
    private JwtAuthFilter jwtAuthFilter;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void disabledUserShouldNotReceiveSecurityContextAuthentication() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        User disabledUser = new User(
                "banned@rently.com", "hash",
                false, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_RENTER"))
        );

        when(tokenProvider.validateAccessToken("valid-token")).thenReturn(true);
        when(tokenProvider.extractEmail("valid-token")).thenReturn("banned@rently.com");
        when(userDetailsService.loadUserByUsername("banned@rently.com")).thenReturn(disabledUser);

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void activeUserShouldPopulateSecurityContextAuthentication() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        User activeUser = new User(
                "active@rently.com", "hash",
                true, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_RENTER"))
        );

        when(tokenProvider.validateAccessToken("valid-token")).thenReturn(true);
        when(tokenProvider.extractEmail("valid-token")).thenReturn("active@rently.com");
        when(userDetailsService.loadUserByUsername("active@rently.com")).thenReturn(activeUser);

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("active@rently.com", SecurityContextHolder.getContext().getAuthentication().getName());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void revokedAccessTokenShouldNotPopulateSecurityContext() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer revoked-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(tokenProvider.validateAccessToken("revoked-token")).thenReturn(true);
        when(tokenProvider.extractJti("revoked-token")).thenReturn("jti-revoked");
        when(tokenRevocationService.isAccessTokenRevoked("jti-revoked")).thenReturn(true);

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }
}
