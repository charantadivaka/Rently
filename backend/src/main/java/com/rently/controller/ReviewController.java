package com.rently.controller;

import com.rently.dto.review.ReviewRequest;
import com.rently.dto.review.ReviewResponse;
import com.rently.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/reviews")
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Submit ratings and reviews")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'RENTER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Submit a new review")
    public ResponseEntity<?> submitReview(
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        reviewService.createReview(request, userDetails.getUsername());
        return ResponseEntity.ok(Map.of("message", "Review submitted successfully"));
    }

    @GetMapping("/vehicle/{vehicleId}")
    @Operation(summary = "Get paginated reviews for a vehicle")
    public ResponseEntity<Page<ReviewResponse>> getVehicleReviews(
            @PathVariable Long vehicleId,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(reviewService.getVehicleReviews(vehicleId, pageable));
    }
}
