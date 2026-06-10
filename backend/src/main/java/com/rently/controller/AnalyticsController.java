package com.rently.controller;

import com.rently.dto.analytics.OwnerAnalyticsDto;
import com.rently.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/analytics")
@RequiredArgsConstructor
@Tag(name = "Analytics", description = "Endpoints for fetching statistics and analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/owner")
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Get analytics for the logged-in owner")
    public ResponseEntity<OwnerAnalyticsDto> getOwnerAnalytics(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(analyticsService.getOwnerAnalytics(userDetails.getUsername()));
    }
}
