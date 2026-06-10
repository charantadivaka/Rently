package com.rently.controller;

import com.rently.model.Inspection;
import com.rently.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/v1/inspections")
@RequiredArgsConstructor
@Tag(name = "Inspections", description = "Pre & post ride damage inspection")
public class InspectionController {

    private final InspectionService inspectionService;

    @PostMapping("/{bookingId}/{type}")
    @Operation(summary = "Submit PRE or POST inspection with photos")
    public ResponseEntity<Inspection> submit(
            @PathVariable Long bookingId,
            @PathVariable String type,      // PRE or POST
            @RequestParam(required = false) String notes,
            @RequestParam(defaultValue = "false") boolean damageFound,
            @RequestPart("files") List<MultipartFile> files,
            @AuthenticationPrincipal UserDetails userDetails) throws IOException {
        return ResponseEntity.ok(inspectionService.submitInspection(
                bookingId, type.toUpperCase(), notes, damageFound, files, userDetails.getUsername()));
    }

    @PutMapping("/{inspectionId}/sign")
    @Operation(summary = "Digitally sign off on an inspection")
    public ResponseEntity<Void> sign(
            @PathVariable Long inspectionId,
            @AuthenticationPrincipal UserDetails userDetails) {
        inspectionService.signInspection(inspectionId, userDetails.getUsername());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "Get all inspections for a booking")
    public ResponseEntity<List<Inspection>> getByBooking(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(inspectionService.getBookingInspections(bookingId, userDetails.getUsername()));
    }
}
