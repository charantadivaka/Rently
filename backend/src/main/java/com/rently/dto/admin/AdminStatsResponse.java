package com.rently.dto.admin;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class AdminStatsResponse {
    private long totalUsers;
    private long totalOwners;
    private long totalRenters;
    private long totalBookings;
    private long activeBookings;
    private BigDecimal totalRevenue;
    private long activeSos;
    private long disputesOpen;
    private long pendingKyc;
}
