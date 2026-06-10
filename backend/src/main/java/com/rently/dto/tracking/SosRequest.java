package com.rently.dto.tracking;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class SosRequest {
    @NotNull
    private Long bookingId;

    @NotNull
    private BigDecimal lat;

    @NotNull
    private BigDecimal lng;

    private String address;
    private String description;
}
