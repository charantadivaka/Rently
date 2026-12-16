package com.rently.dto.dispute;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResolveDisputeRequest {
    @NotBlank(message = "Resolution notes are required")
    @Size(max = 2000, message = "Resolution notes must not exceed 2000 characters")
    private String resolution;
}
