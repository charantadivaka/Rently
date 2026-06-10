package com.rently.controller;

import com.rently.model.Vehicle;
import com.rently.model.enums.VehicleType;
import com.rently.repository.VehicleRepository;
import com.rently.exception.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/v1/vehicles")
@RequiredArgsConstructor
@Tag(name = "Vehicles", description = "List, search and manage vehicles")
public class VehicleController {

    private final VehicleRepository vehicleRepository;

    @GetMapping("/search")
    @Operation(summary = "Search available vehicles with optional filters")
    public ResponseEntity<Page<Vehicle>> search(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @PageableDefault(size = 12, sort = "avgRating") Pageable pageable) {

        VehicleType vType = (type != null) ? VehicleType.valueOf(type.toUpperCase()) : null;
        return ResponseEntity.ok(vehicleRepository.searchVehicles(vType, minPrice, maxPrice, pageable));
    }

    @GetMapping("/nearby")
    @Operation(summary = "Find vehicles near a GPS coordinate (within radius km)")
    public ResponseEntity<List<Vehicle>> nearby(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "10") double radius) {
        return ResponseEntity.ok(vehicleRepository.findNearbyVehicles(lat, lng, radius));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get vehicle details by ID")
    public ResponseEntity<Vehicle> getById(@PathVariable Long id) {
        Vehicle v = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
        return ResponseEntity.ok(v);
    }

    @GetMapping("/my")
    @Operation(summary = "Get all vehicles owned by current user")
    public ResponseEntity<List<Vehicle>> myVehicles(@AuthenticationPrincipal UserDetails userDetails) {
        // Simplified — would use UserRepository in full service
        return ResponseEntity.ok(List.of());
    }
}
