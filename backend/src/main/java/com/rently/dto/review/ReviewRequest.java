package com.rently.dto.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewRequest {
    @NotNull
    private Long bookingId;

    @Min(1) @Max(5)
    private int rating;

    private String comment;
    
    @NotNull
    private String reviewType; // OWNER_TO_RENTER, RENTER_TO_OWNER, RENTER_TO_VEHICLE
}
