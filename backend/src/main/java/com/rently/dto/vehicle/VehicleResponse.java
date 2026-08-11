package com.rently.dto.vehicle;

import com.rently.dto.booking.BookingResponse;
import com.rently.model.Vehicle;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Data @Builder
public class VehicleResponse {
    private Long id;
    private String vehicleType;
    private String brand;
    private String model;
    private int year;
    private String color;
    private BigDecimal basePricePerHour;
    private BigDecimal securityDeposit;
    private String locationAddress;
    private BigDecimal locationLat;
    private BigDecimal locationLng;
    private String fuelType;
    private String transmission;
    private int seatingCapacity;
    private String description;
    private boolean available;
    private double avgRating;
    private int totalTrips;
    private List<MediaDto> mediaList;
    private BookingResponse.UserSummary owner;

    @Data @Builder
    public static class MediaDto {
        private Long id;
        private String url;
        private String mediaType;
        private boolean primary;
    }

    public static VehicleResponse fromEntity(Vehicle v) {
        return VehicleResponse.builder()
                .id(v.getId())
                .vehicleType(v.getVehicleType().name())
                .brand(v.getBrand())
                .model(v.getModel())
                .year(v.getYear())
                .color(v.getColor())
                .basePricePerHour(v.getBasePricePerHour())
                .securityDeposit(v.getSecurityDeposit())
                .locationAddress(v.getLocationAddress())
                .locationLat(v.getLocationLat())
                .locationLng(v.getLocationLng())
                .fuelType(v.getFuelType())
                .transmission(v.getTransmission())
                .seatingCapacity(v.getSeatingCapacity())
                .description(v.getDescription())
                .available(v.isAvailable())
                .avgRating(v.getAvgRating() != null ? v.getAvgRating().doubleValue() : 0.0)
                .totalTrips(v.getTotalTrips())
                .mediaList(v.getMediaList().stream()
                        .map(m -> MediaDto.builder()
                                .id(m.getId())
                                .url(m.getUrl())
                                .mediaType(m.getMediaType())
                                .primary(m.isPrimary())
                                .build())
                        .collect(Collectors.toList()))
                .owner(BookingResponse.UserSummary.builder()
                        .id(v.getOwner().getId())
                        .name(v.getOwner().getName())
                        .profilePicUrl(v.getOwner().getProfilePicUrl())
                        .avgRating(v.getOwner().getAvgRating() != null ? v.getOwner().getAvgRating().doubleValue() : 0.0)
                        .build())
                .build();
    }
}
