package com.rently.controller;

import com.rently.dto.dispute.DisputeRequest;
import com.rently.model.Dispute;
import com.rently.service.DisputeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/disputes")
@RequiredArgsConstructor
@Tag(name = "Disputes", description = "Dispute resolution and ticketing system")
public class DisputeController {

    private final DisputeService disputeService;

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'RENTER', 'BOTH')")
    @Operation(summary = "Raise a new dispute")
    public ResponseEntity<?> raiseDispute(
            @Valid @RequestBody DisputeRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        disputeService.raiseDispute(req, userDetails.getUsername());
        return ResponseEntity.ok(Map.of("message", "Dispute raised successfully"));
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('OWNER', 'RENTER', 'BOTH')")
    @Operation(summary = "Get my disputes")
    public ResponseEntity<List<Dispute>> getMyDisputes(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(disputeService.getMyDisputes(userDetails.getUsername()));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get all pending disputes (Admin only)")
    public ResponseEntity<List<Dispute>> getPendingDisputes() {
        return ResponseEntity.ok(disputeService.getAllPendingDisputes());
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Resolve a dispute (Admin only)")
    public ResponseEntity<?> resolveDispute(
            @PathVariable Long id,
            @RequestBody Map<String, String> payload,
            @AuthenticationPrincipal UserDetails userDetails) {
        String resolution = payload.get("resolution");
        disputeService.resolveDispute(id, resolution, userDetails.getUsername());
        return ResponseEntity.ok(Map.of("message", "Dispute resolved successfully"));
    }
}
