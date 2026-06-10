package com.rently.controller;

import com.rently.service.KycService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/v1/kyc")
@RequiredArgsConstructor
@Tag(name = "KYC Verification", description = "Endpoints for document verification")
public class KycController {

    private final KycService kycService;

    @PostMapping("/aadhaar")
    @Operation(summary = "Verify Aadhaar document")
    public ResponseEntity<?> verifyAadhaar(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("file") MultipartFile file) {
        kycService.verifyAadhaar(userDetails.getUsername(), file);
        return ResponseEntity.ok(Map.of("message", "Aadhaar verified successfully"));
    }

    @PostMapping("/dl")
    @Operation(summary = "Verify Driving License document")
    public ResponseEntity<?> verifyDrivingLicense(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("file") MultipartFile file) {
        kycService.verifyDrivingLicense(userDetails.getUsername(), file);
        return ResponseEntity.ok(Map.of("message", "Driving License verified successfully"));
    }
}
