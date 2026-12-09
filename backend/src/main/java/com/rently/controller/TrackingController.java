package com.rently.controller;

import com.rently.dto.tracking.GpsPingRequest;
import com.rently.dto.tracking.SosEventDto;
import com.rently.dto.tracking.SosRequest;
import com.rently.exception.UnauthorizedException;
import com.rently.service.TrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/v1/tracking")
@RequiredArgsConstructor
@Tag(name = "Tracking & SOS", description = "Real-time GPS tracking and emergency SOS")
public class TrackingController {

    private final TrackingService trackingService;

    @PostMapping("/ping")
    @Operation(summary = "Send GPS location ping for active booking")
    public ResponseEntity<Void> ping(
            @Valid @RequestBody GpsPingRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        trackingService.recordPing(req, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{bookingId}/live")
    @Operation(summary = "Get current live location for a booking")
    public ResponseEntity<Map<String, Object>> getLiveLocation(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(trackingService.getLiveLocation(bookingId, userDetails.getUsername()));
    }

    @PostMapping("/sos")
    @Operation(summary = "Trigger SOS emergency alert")
    public ResponseEntity<SosEventDto> triggerSos(
            @Valid @RequestBody SosRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(trackingService.triggerSos(req, userDetails.getUsername()));
    }

    @PutMapping("/sos/{sosId}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Resolve an active SOS event (admin only)")
    public ResponseEntity<Void> resolveSos(
            @PathVariable Long sosId,
            @AuthenticationPrincipal UserDetails userDetails) {
        trackingService.resolveSos(sosId, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }

    // WebSocket: Client sends GPS pings to /app/tracking.ping
    @MessageMapping("/tracking.ping")
    public void handleWebSocketPing(@Valid @Payload GpsPingRequest req, Principal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthenticated WebSocket GPS ping");
        }
        trackingService.recordPing(req, principal.getName());
    }
}
