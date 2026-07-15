package com.rently.dto.payment;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateOrderRequest {
    @NotNull(message = "Booking ID is required")
    private Long bookingId;
}
