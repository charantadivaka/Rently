package com.rently.dto.vehicle;

import com.rently.model.VehicleAvailability;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AvailabilityDto {
    private Long id;
    private Long vehicleId;
    private LocalDateTime availableFrom;
    private LocalDateTime availableTo;
    private boolean blocked;
    private String blockReason;

    public static AvailabilityDto fromEntity(VehicleAvailability va) {
        return AvailabilityDto.builder()
                .id(va.getId())
                .vehicleId(va.getVehicle().getId())
                .availableFrom(va.getAvailableFrom())
                .availableTo(va.getAvailableTo())
                .blocked(va.isBlocked())
                .blockReason(va.getBlockReason())
                .build();
    }
}
