package com.rently.service;

import com.rently.dto.analytics.OwnerAnalyticsDto;
import com.rently.exception.BusinessException;
import com.rently.model.User;
import com.rently.repository.BookingRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public OwnerAnalyticsDto getOwnerAnalytics(String email) {
        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));

        int totalVehicles = (int) vehicleRepository.countByOwnerIdAndDeletedFalse(owner.getId());
        int totalBookings = (int) bookingRepository.countByOwnerId(owner.getId());
        BigDecimal totalRevenue = bookingRepository.sumCompletedOwnerPayoutByOwnerId(owner.getId());
        if (totalRevenue == null) {
            totalRevenue = BigDecimal.ZERO;
        }

        Map<String, BigDecimal> revenueByMonth = new TreeMap<>();
        List<Object[]> rows = bookingRepository.sumMonthlyCompletedPayoutByOwnerId(owner.getId());
        for (Object[] row : rows) {
            if (row[0] != null && row[1] != null) {
                revenueByMonth.put(row[0].toString(), (BigDecimal) row[1]);
            }
        }

        return OwnerAnalyticsDto.builder()
                .totalVehicles(totalVehicles)
                .totalBookings(totalBookings)
                .totalRevenue(totalRevenue)
                .averageRating(owner.getAvgRating() != null ? owner.getAvgRating().doubleValue() : 0.0)
                .revenueByMonth(revenueByMonth)
                .build();
    }
}
