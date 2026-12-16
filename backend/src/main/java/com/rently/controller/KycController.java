package com.rently.controller;

import com.rently.dto.kyc.KycDocumentDto;
import com.rently.service.KycService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/kyc")
@RequiredArgsConstructor
@Tag(name = "KYC Verification", description = "Endpoints for document verification")
public class KycController {

    private final KycService kycService;

    @PostMapping("/aadhaar")
    @Operation(summary = "Submit Aadhaar document for verification")
    public ResponseEntity<?> verifyAadhaar(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("file") MultipartFile file) {
        kycService.verifyAadhaar(userDetails.getUsername(), file);
        return ResponseEntity.ok(Map.of("message", "Aadhaar submitted for verification"));
    }

    @PostMapping("/dl")
    @Operation(summary = "Submit Driving License document for verification")
    public ResponseEntity<?> verifyDrivingLicense(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("file") MultipartFile file) {
        kycService.verifyDrivingLicense(userDetails.getUsername(), file);
        return ResponseEntity.ok(Map.of("message", "Driving License submitted for verification"));
    }

    @GetMapping("/my")
    @Operation(summary = "Get current user's KYC document submissions")
    public ResponseEntity<List<KycDocumentDto>> myDocuments(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(kycService.getMyKycDocuments(userDetails.getUsername()));
    }

    @GetMapping("/files/{userId}/{filename:.+}")
    @Operation(summary = "Download an authorized KYC document")
    public ResponseEntity<Resource> getKycFile(
            @PathVariable Long userId,
            @PathVariable String filename,
            @AuthenticationPrincipal UserDetails userDetails) {
        Resource resource = kycService.loadKycFile(userId, filename, userDetails.getUsername());
        String downloadName = resource.getFilename() != null ? resource.getFilename() : filename;
        return ResponseEntity.ok()
                .contentType(filename.toLowerCase().endsWith(".pdf") ? MediaType.APPLICATION_PDF : MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(downloadName).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
