package com.rently.dto.vehicle;

import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateVehicleRequest {
    @DecimalMin(value = "1.00", message = "Price per hour must be at least 1.00")
    private BigDecimal basePricePerHour;

    @DecimalMin(value = "0.00", message = "Security deposit cannot be negative")
    private BigDecimal securityDeposit;

    private String locationAddress;
    private BigDecimal locationLat;
    private BigDecimal locationLng;
    private String description;
    private String color;
    private Boolean available;
}
