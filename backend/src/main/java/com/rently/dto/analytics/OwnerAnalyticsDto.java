package com.rently.dto.analytics;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
public class OwnerAnalyticsDto {
    private int totalVehicles;
    private int totalBookings;
    private BigDecimal totalRevenue;
    private double averageRating;
    private Map<String, BigDecimal> revenueByMonth;
}
