package com.rently.controller;

import com.rently.dto.admin.AdminStatsResponse;
import com.rently.dto.admin.KycReviewRequest;
import com.rently.dto.dispute.DisputeResponse;
import com.rently.dto.kyc.KycDocumentDto;
import com.rently.dto.tracking.SosEventDto;
import com.rently.service.AdminService;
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

/**
 * Administrative REST endpoints for platform metrics, KYC review, disputes, and active SOS events.
 */
@RestController
@RequestMapping("/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Platform administration, KYC review, disputes, and SOS monitoring")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    @Operation(summary = "Get platform-wide KPI statistics")
    public ResponseEntity<AdminStatsResponse> getStats() {
        return ResponseEntity.ok(adminService.getPlatformStats());
    }

    @GetMapping("/kyc/pending")
    @Operation(summary = "List all pending KYC submissions")
    public ResponseEntity<List<KycDocumentDto>> getPendingKyc() {
        return ResponseEntity.ok(adminService.getPendingKycDocuments());
    }

    @PutMapping("/kyc/{id}/review")
    @Operation(summary = "Approve or reject a pending KYC document")
    public ResponseEntity<KycDocumentDto> reviewKyc(
            @PathVariable Long id,
            @Valid @RequestBody KycReviewRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(adminService.reviewKycDocument(id, request, userDetails.getUsername()));
    }

    @GetMapping("/disputes")
    @Operation(summary = "List platform disputes filtered by status")
    public ResponseEntity<List<DisputeResponse>> getDisputes(
            @RequestParam(required = false, defaultValue = "PENDING") String status) {
        return ResponseEntity.ok(adminService.getDisputes(status));
    }

    @GetMapping("/sos/active")
    @Operation(summary = "List all currently active SOS emergency events")
    public ResponseEntity<List<SosEventDto>> getActiveSos() {
        return ResponseEntity.ok(adminService.getActiveSosEvents());
    }
}
