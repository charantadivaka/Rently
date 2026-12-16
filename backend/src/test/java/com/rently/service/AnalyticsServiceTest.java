package com.rently.service;

import com.rently.dto.analytics.OwnerAnalyticsDto;
import com.rently.model.User;
import com.rently.repository.BookingRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void getOwnerAnalyticsUsesSqlAggregatesAndReadOnlyTransaction() throws NoSuchMethodException {
        Transactional tx = AnalyticsService.class.getMethod("getOwnerAnalytics", String.class)
                .getAnnotation(Transactional.class);
        assertNotNull(tx);
        assertTrue(tx.readOnly());

        User owner = User.builder().id(7L).email("owner@test.com").avgRating(new BigDecimal("4.75")).build();
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(vehicleRepository.countByOwnerIdAndDeletedFalse(7L)).thenReturn(3L);
        when(bookingRepository.countByOwnerId(7L)).thenReturn(8L);
        when(bookingRepository.sumCompletedOwnerPayoutByOwnerId(7L)).thenReturn(new BigDecimal("1250.50"));
        when(bookingRepository.sumMonthlyCompletedPayoutByOwnerId(7L)).thenReturn(List.of(
                new Object[]{"2026-03", new BigDecimal("450.00")},
                new Object[]{"2026-04", new BigDecimal("800.50")}
        ));

        OwnerAnalyticsDto dto = analyticsService.getOwnerAnalytics("owner@test.com");

        assertEquals(3, dto.getTotalVehicles());
        assertEquals(8, dto.getTotalBookings());
        assertEquals(new BigDecimal("1250.50"), dto.getTotalRevenue());
        assertEquals(4.75, dto.getAverageRating());
        assertEquals(new BigDecimal("450.00"), dto.getRevenueByMonth().get("2026-03"));
        assertEquals(new BigDecimal("800.50"), dto.getRevenueByMonth().get("2026-04"));
        verify(vehicleRepository, never()).findByOwnerId(anyLong());
        verify(bookingRepository, never()).findByOwnerId(anyLong());
    }
}
