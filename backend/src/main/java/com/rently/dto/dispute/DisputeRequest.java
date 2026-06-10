package com.rently.dto.dispute;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DisputeRequest {
    @NotNull
    private Long bookingId;

    @NotBlank
    private String reason;

    @NotBlank
    private String description;
}
