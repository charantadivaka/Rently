package com.rently.controller;

import com.rently.dto.vehicle.AvailabilityDto;
import com.rently.dto.vehicle.UpdateVehicleRequest;
import com.rently.dto.vehicle.VehicleResponse;
import com.rently.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/v1/vehicles")
@RequiredArgsConstructor
@Tag(name = "Vehicles", description = "List, search and manage vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    @GetMapping("/search")
    @Operation(summary = "Search available vehicles with optional filters")
    public ResponseEntity<Page<VehicleResponse>> search(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @PageableDefault(size = 12, sort = "avgRating") Pageable pageable) {
        return ResponseEntity.ok(vehicleService.search(type, minPrice, maxPrice, pageable));
    }

    @GetMapping("/nearby")
    @Operation(summary = "Find vehicles near a GPS coordinate (within radius km)")
    public ResponseEntity<List<VehicleResponse>> nearby(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "10") double radius) {
        return ResponseEntity.ok(vehicleService.nearby(lat, lng, radius));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get vehicle details by ID")
    public ResponseEntity<VehicleResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(vehicleService.getById(id));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Create a new vehicle listing with photos")
    public ResponseEntity<VehicleResponse> createVehicle(
            @RequestParam String vehicleType,
            @RequestParam String brand,
            @RequestParam String model,
            @RequestParam int year,
            @RequestParam(required = false) String color,
            @RequestParam String licensePlate,
            @RequestParam(defaultValue = "PETROL") String fuelType,
            @RequestParam(defaultValue = "MANUAL") String transmission,
            @RequestParam(defaultValue = "2") int seatingCapacity,
            @RequestParam BigDecimal basePricePerHour,
            @RequestParam(defaultValue = "500.00") BigDecimal securityDeposit,
            @RequestParam String locationAddress,
            @RequestParam(required = false) BigDecimal locationLat,
            @RequestParam(required = false) BigDecimal locationLng,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "0") int primaryIndex,
            @RequestPart("images") List<MultipartFile> images,
            @AuthenticationPrincipal UserDetails userDetails) {

        VehicleResponse vehicle = vehicleService.createVehicle(
                vehicleType, brand, model, year, color, licensePlate,
                fuelType, transmission, seatingCapacity, basePricePerHour,
                securityDeposit, locationAddress, locationLat, locationLng,
                description, primaryIndex, images, userDetails.getUsername()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicle);
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Get all vehicles owned by current user")
    public ResponseEntity<List<VehicleResponse>> myVehicles(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(vehicleService.myVehicles(userDetails.getUsername()));
    }

    @GetMapping("/{id}/availability")
    @Operation(summary = "Get vehicle availability blocks")
    public ResponseEntity<List<AvailabilityDto>> getAvailability(@PathVariable Long id) {
        return ResponseEntity.ok(vehicleService.getAvailability(id));
    }

    @PostMapping("/{id}/block")
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Block vehicle availability for a specific period")
    public ResponseEntity<AvailabilityDto> blockAvailability(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(vehicleService.blockAvailability(id, from, to, reason, userDetails.getUsername()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Update vehicle listing details")
    public ResponseEntity<VehicleResponse> updateVehicle(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVehicleRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(vehicleService.updateVehicle(id, req, userDetails.getUsername()));
    }

    @PatchMapping("/{id}/availability")
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Toggle vehicle availability status")
    public ResponseEntity<VehicleResponse> toggleAvailability(
            @PathVariable Long id,
            @RequestParam boolean available,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(vehicleService.toggleAvailability(id, available, userDetails.getUsername()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'BOTH', 'ADMIN')")
    @Operation(summary = "Delete a vehicle listing")
    public ResponseEntity<Void> deleteVehicle(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        vehicleService.deleteVehicle(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}
