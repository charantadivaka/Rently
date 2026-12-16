package com.rently.controller;

import com.rently.dto.inspection.InspectionResponse;
import com.rently.service.InspectionService;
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

@RestController
@RequestMapping("/v1/inspections")
@RequiredArgsConstructor
@Tag(name = "Inspections", description = "Pre/Post ride vehicle inspections")
public class InspectionController {

    private final InspectionService inspectionService;

    @PostMapping("/{bookingId}/{inspectionType}")
    @Operation(summary = "Submit a pre or post-ride inspection")
    public ResponseEntity<Void> submitInspection(
            @PathVariable Long bookingId,
            @PathVariable String inspectionType,
            @RequestParam("notes") String notes,
            @RequestParam("damageFound") boolean damageFound,
            @RequestParam("files") List<MultipartFile> files,
            @AuthenticationPrincipal UserDetails userDetails) {
        inspectionService.submitInspection(bookingId, inspectionType, notes, damageFound, files,
                userDetails.getUsername());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}/sign")
    @Operation(summary = "Sign an inspection report")
    public ResponseEntity<Void> signInspection(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        inspectionService.signInspection(id, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "Get all inspections for a booking")
    public ResponseEntity<List<InspectionResponse>> getBookingInspections(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(inspectionService.getBookingInspections(bookingId, userDetails.getUsername()));
    }

    @GetMapping("/files/{bookingId}/{filename:.+}")
    @Operation(summary = "Download an authorized inspection media file")
    public ResponseEntity<Resource> getInspectionFile(
            @PathVariable Long bookingId,
            @PathVariable String filename,
            @AuthenticationPrincipal UserDetails userDetails) {
        Resource resource = inspectionService.loadInspectionFile(bookingId, filename, userDetails.getUsername());
        String downloadName = resource.getFilename() != null ? resource.getFilename() : filename;
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(downloadName).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}