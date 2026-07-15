package com.rently.controller;

import com.rently.dto.booking.BookingRequest;
import com.rently.dto.booking.BookingResponse;
import com.rently.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/bookings")
@RequiredArgsConstructor
@Tag(name = "Bookings", description = "Create and manage vehicle bookings")
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @Operation(summary = "Create a new booking request")
    public ResponseEntity<BookingResponse> create(
            @Valid @RequestBody BookingRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createBooking(req, userDetails.getUsername()));
    }

    @PutMapping("/{id}/confirm")
    @Operation(summary = "Owner confirms a pending booking")
    public ResponseEntity<BookingResponse> confirm(@PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookingService.confirmBooking(id, userDetails.getUsername()));
    }

    @PutMapping("/{id}/start")
    @Operation(summary = "Renter starts the ride (changes status to ACTIVE)")
    public ResponseEntity<BookingResponse> start(@PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookingService.startRide(id, userDetails.getUsername()));
    }

    @PutMapping("/{id}/complete")
    @Operation(summary = "Owner marks ride as completed")
    public ResponseEntity<BookingResponse> complete(@PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookingService.completeRide(id, userDetails.getUsername()));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel a booking (owner or renter)")
    public ResponseEntity<BookingResponse> cancel(@PathVariable Long id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookingService.cancelBooking(id, userDetails.getUsername(), reason));
    }

    @GetMapping("/my-rentals")
    @Operation(summary = "Get all bookings as renter (paginated)")
    public ResponseEntity<Page<BookingResponse>> myRentals(
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(bookingService.getRenterBookings(userDetails.getUsername(), pageable));
    }

    @GetMapping("/my-listings")
    @Operation(summary = "Get all bookings as owner (paginated)")
    public ResponseEntity<Page<BookingResponse>> myListings(
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(bookingService.getOwnerBookings(userDetails.getUsername(), pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single booking by ID")
    public ResponseEntity<BookingResponse> getBookingById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookingService.getBookingById(id, userDetails.getUsername()));
    }
}
