package com.rently.dto.booking;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder
public class BookingResponse {
    private Long id;
    private String bookingCode;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal totalHours;
    private BigDecimal baseAmount;
    private BigDecimal platformFee;
    private BigDecimal securityDeposit;
    private BigDecimal totalAmount;
    private BigDecimal ownerPayout;
    private String pickupLocation;
    private boolean surgePriceApplied;
    private boolean hasReviewed;
    private boolean hasReviewedVehicle;
    private boolean hasReviewedUser;
    private VehicleSummary vehicle;
    private UserSummary owner;
    private UserSummary renter;

    @Data @Builder
    public static class VehicleSummary {
        private Long id;
        private String brand;
        private String model;
        private String vehicleType;
        private String primaryImageUrl;
    }

    @Data @Builder
    public static class UserSummary {
        private Long id;
        private String name;
        private String profilePicUrl;
        private double avgRating;
    }
}
