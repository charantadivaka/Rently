package com.rently.security;

import com.rently.config.RateLimitInterceptor;
import com.rently.config.SecurityConfig;
import com.rently.config.WebMvcConfig;
import com.rently.controller.KycController;
import com.rently.exception.GlobalExceptionHandler;
import com.rently.service.KycService;
import com.rently.service.TokenRevocationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = KycController.class)
@TestPropertySource(properties = {
        "app.cors.allowed-origins= http://localhost:4200 , https://app.rently.test ",
        "jwt.secret=test-secret-key-minimum-32-chars-long-for-hs256",
        "chat.encryption.key=test-aes-key-32-chars-minimum-length"
})
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        WebMvcConfig.class,
        RateLimitInterceptor.class,
        GlobalExceptionHandler.class
})
class SecurityHardeningWebMvcTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CorsConfigurationSource corsConfigurationSource;

    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean private UserDetailsServiceImpl userDetailsService;
    @MockBean private TokenRevocationService tokenRevocationService;
    @MockBean private KycService kycService;

    @Test
    void swaggerIsForbiddenOutsideDevProfile() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isForbidden());
    }

    @Test
    void corsOriginsAreTrimmedCleanly() {
        CorsConfiguration cors = corsConfigurationSource.getCorsConfiguration(new MockHttpServletRequest("GET", "/v1/vehicles/search"));
        assertNotNull(cors);
        assertEquals(List.of("http://localhost:4200", "https://app.rently.test"), cors.getAllowedOrigins());
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void kycFileDownloadIncludesAttachmentAndNosniffHeaders() throws Exception {
        when(kycService.loadKycFile(5L, "aadhaar.png", "admin@test.com"))
                .thenReturn(new ByteArrayResource("png-data".getBytes()) {
                    @Override
                    public String getFilename() {
                        return "aadhaar.png";
                    }
                });

        mockMvc.perform(get("/v1/kyc/files/5/aadhaar.png"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"aadhaar.png\""));
    }
}
