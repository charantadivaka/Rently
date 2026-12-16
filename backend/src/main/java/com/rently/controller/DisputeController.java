package com.rently.controller;

import com.rently.dto.dispute.DisputeRequest;
import com.rently.dto.dispute.DisputeResponse;
import com.rently.dto.dispute.ResolveDisputeRequest;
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


@RestController
@RequestMapping("/v1/disputes")
@RequiredArgsConstructor
@Tag(name = "Disputes", description = "Raise and manage booking disputes")
public class DisputeController {

    private final DisputeService disputeService;

    @PostMapping
    @Operation(summary = "Raise a new dispute for a booking")
    public ResponseEntity<Void> raiseDispute(@Valid @RequestBody DisputeRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        disputeService.raiseDispute(req, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get details of a single dispute")
    public ResponseEntity<DisputeResponse> getDisputeById(@PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(disputeService.getDisputeById(id, userDetails.getUsername()));
    }

    @GetMapping("/my-disputes")
    @Operation(summary = "Get all disputes raised by the current user")
    public ResponseEntity<List<DisputeResponse>> getMyDisputes(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(disputeService.getMyDisputes(userDetails.getUsername()));
    }

    @PutMapping("/{id}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Resolve a dispute (Admin only)")
    public ResponseEntity<Void> resolveDispute(@PathVariable Long id,
            @Valid @RequestBody ResolveDisputeRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        disputeService.resolveDispute(id, req.getResolution().trim(), userDetails.getUsername());
        return ResponseEntity.ok().build();
    }
}