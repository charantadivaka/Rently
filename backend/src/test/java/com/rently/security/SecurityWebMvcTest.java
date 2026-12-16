package com.rently.security;

import com.rently.config.RateLimitInterceptor;
import com.rently.config.SecurityConfig;
import com.rently.config.WebMvcConfig;
import com.rently.controller.AdminController;
import com.rently.controller.BookingController;
import com.rently.controller.VehicleController;
import com.rently.dto.admin.AdminStatsResponse;
import com.rently.exception.ForbiddenException;
import com.rently.exception.GlobalExceptionHandler;
import com.rently.service.AdminService;
import com.rently.service.BookingService;
import com.rently.service.TokenRevocationService;
import com.rently.service.VehicleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AdminController.class, VehicleController.class, BookingController.class})
@ActiveProfiles("dev")
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        WebMvcConfig.class,
        RateLimitInterceptor.class,
        GlobalExceptionHandler.class
})
class SecurityWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean private UserDetailsServiceImpl userDetailsService;
    @MockBean private TokenRevocationService tokenRevocationService;
    @MockBean private AdminService adminService;
    @MockBean private VehicleService vehicleService;
    @MockBean private BookingService bookingService;

    @Test
    void adminStats_unauthenticated_isForbidden() throws Exception {
        mockMvc.perform(get("/v1/admin/stats"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "renter@test.com", roles = "RENTER")
    void adminStats_asRenter_returns403() throws Exception {
        mockMvc.perform(get("/v1/admin/stats"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void adminStats_asAdmin_returns200() throws Exception {
        when(adminService.getPlatformStats()).thenReturn(
                AdminStatsResponse.builder()
                        .totalUsers(12)
                        .totalOwners(4)
                        .totalRenters(8)
                        .totalBookings(20)
                        .activeBookings(3)
                        .totalRevenue(new BigDecimal("4500.00"))
                        .activeSos(1)
                        .disputesOpen(2)
                        .pendingKyc(5)
                        .build()
        );

        mockMvc.perform(get("/v1/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(12))
                .andExpect(jsonPath("$.activeSos").value(1));
    }

    @Test
    void myVehicles_unauthenticated_isForbidden() throws Exception {
        mockMvc.perform(get("/v1/vehicles/my"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "renter@test.com", roles = "RENTER")
    void myVehicles_asRenter_returns403() throws Exception {
        mockMvc.perform(get("/v1/vehicles/my"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "owner@test.com", roles = "OWNER")
    void myVehicles_asOwner_returns200() throws Exception {
        when(vehicleService.myVehicles("owner@test.com")).thenReturn(List.of());

        mockMvc.perform(get("/v1/vehicles/my"))
                .andExpect(status().isOk());
    }

    @Test
    void publicVehicleSearch_unauthenticated_returns200() throws Exception {
        when(vehicleService.search(any(), any(), any(), any())).thenReturn(Page.empty());

        mockMvc.perform(get("/v1/vehicles/search"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "other@test.com", roles = "RENTER")
    void getBooking_idorForbidden_returns403() throws Exception {
        when(bookingService.getBookingById(eq(99L), eq("other@test.com")))
                .thenThrow(new ForbiddenException("Not authorized for this booking"));

        mockMvc.perform(get("/v1/bookings/99"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Not authorized for this booking"));
    }

    @Test
    void createBooking_unauthenticated_isForbidden() throws Exception {
        mockMvc.perform(post("/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void nearbyVehicles_invalidLatitude_returns400() throws Exception {
        mockMvc.perform(get("/v1/vehicles/nearby")
                        .param("lat", "95.0")
                        .param("lng", "77.5")
                        .param("radius", "10"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void publicVehicleSearch_invalidEnum_returns400() throws Exception {
        when(vehicleService.search(eq("BADTYPE"), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("No enum constant VehicleType.BADTYPE"));

        mockMvc.perform(get("/v1/vehicles/search").param("type", "BADTYPE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(username = "renter@test.com", roles = "RENTER")
    void createBooking_dataIntegrityViolation_returns409() throws Exception {
        when(bookingService.createBooking(any(), eq("renter@test.com")))
                .thenThrow(new DataIntegrityViolationException("Duplicate constraint"));

        String validBody = """
                {"vehicleId":1,"startTime":"2030-05-01T10:00:00","endTime":"2030-05-01T12:00:00","pickupLocation":"A"}
                """;
        mockMvc.perform(post("/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Request conflicts with existing data or constraints"));
    }
}
