package com.rently.service;

import com.rently.dto.analytics.OwnerAnalyticsDto;
import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.repository.BookingRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;

    public OwnerAnalyticsDto getOwnerAnalytics(String email) {
        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));

        List<Vehicle> vehicles = vehicleRepository.findByOwnerId(owner.getId());
        List<Booking> bookings = bookingRepository.findByOwnerId(owner.getId());

        int totalVehicles = vehicles.size();
        int totalBookings = bookings.size();
        
        BigDecimal totalRevenue = BigDecimal.ZERO;
        Map<String, BigDecimal> revenueByMonth = new TreeMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM");

        for (Booking b : bookings) {
            if (b.getStatus() == BookingStatus.COMPLETED) {
                totalRevenue = totalRevenue.add(b.getOwnerPayout());
                String month = b.getEndTime().format(formatter);
                revenueByMonth.put(month, revenueByMonth.getOrDefault(month, BigDecimal.ZERO).add(b.getOwnerPayout()));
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
