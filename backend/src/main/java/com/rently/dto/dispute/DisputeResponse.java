package com.rently.dto.dispute;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DisputeResponse {
    private Long id;
    private String status;
    private String reason;
    private String description;
    private String adminResolution;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private UserSummary resolvedBy;
    private UserSummary raisedBy;
    private BookingSummary booking;

    @Data
    @Builder
    public static class UserSummary {
        private Long id;
        private String name;
        private String email;
    }

    @Data
    @Builder
    public static class BookingSummary {
        private Long id;
        private String bookingCode;
        private VehicleSummary vehicle;
        private UserSummary owner;
        private UserSummary renter;
    }

    @Data
    @Builder
    public static class VehicleSummary {
        private Long id;
        private String brand;
        private String model;
    }
}