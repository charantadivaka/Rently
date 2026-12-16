package com.rently.service;

import com.rently.dto.dispute.DisputeRequest;
import com.rently.dto.dispute.DisputeResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.model.Booking;
import com.rently.model.Dispute;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.model.User;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DisputeService {

    private final DisputeRepository disputeRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;

    @Transactional
    public void raiseDispute(DisputeRequest req, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(req.getBookingId())
                .orElseThrow(() -> new BusinessException("Booking not found"));

        boolean isOwner = booking.getOwner().getId().equals(user.getId());
        boolean isRenter = booking.getRenter().getId().equals(user.getId());
        if (!isOwner && !isRenter) {
            throw new ForbiddenException("Only the owner or renter can raise a dispute for this booking");
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED
                && booking.getStatus() != BookingStatus.ACTIVE
                && booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BusinessException("Disputes can only be raised for CONFIRMED, ACTIVE, or COMPLETED bookings");
        }

        boolean hasOpenDispute = disputeRepository.findByBookingId(booking.getId()).stream()
                .anyMatch(d -> "PENDING".equalsIgnoreCase(d.getStatus())
                        || "IN_REVIEW".equalsIgnoreCase(d.getStatus())
                        || "OPEN".equalsIgnoreCase(d.getStatus()));
        if (hasOpenDispute) {
            throw new BusinessException("An open dispute already exists for this booking");
        }

        User againstUser = isRenter ? booking.getOwner() : booking.getRenter();

        Dispute dispute = Dispute.builder()
                .booking(booking)
                .raisedBy(user)
                .againstUser(againstUser)
                .type(mapDisputeType(req.getReason()))
                .reason(req.getReason().trim())
                .description(req.getDescription().trim())
                .status("PENDING")
                .build();

        disputeRepository.save(dispute);
    }

    private String mapDisputeType(String reason) {
        if (reason == null) return "OTHER";
        String upper = reason.trim().toUpperCase();
        if (upper.contains("DAMAGE")) return "DAMAGE";
        if (upper.contains("PAYMENT")) return "PAYMENT";
        if (upper.contains("LATE")) return "LATE_RETURN";
        if (upper.contains("BEHAVIOUR") || upper.contains("BEHAVIOR")) return "BEHAVIOUR";
        return "OTHER";
    }

    @Transactional
    public void resolveDispute(Long disputeId, String resolution, String adminEmail) {
        if (resolution == null || resolution.isBlank()) {
            throw new BusinessException("Resolution notes are required");
        }

        // Admin authorization is handled by Spring Security @PreAuthorize on controller
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new BusinessException("Admin user not found"));

        Dispute dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new BusinessException("Dispute not found"));

        if ("RESOLVED".equalsIgnoreCase(dispute.getStatus()) || "REJECTED".equalsIgnoreCase(dispute.getStatus())) {
            throw new BusinessException("Dispute is already finalized");
        }

        dispute.setStatus("RESOLVED");
        dispute.setAdminResolution(resolution.trim());
        dispute.setResolvedBy(admin);
        dispute.setResolvedAt(LocalDateTime.now());

        disputeRepository.save(dispute);

        Booking booking = dispute.getBooking();
        if (booking != null && booking.getStatus() == BookingStatus.DISPUTED) {
            booking.setStatus(BookingStatus.COMPLETED);
            bookingRepository.save(booking);
            Vehicle vehicle = booking.getVehicle();
            if (vehicle != null) {
                vehicle.setTotalTrips(vehicle.getTotalTrips() + 1);
                vehicleRepository.save(vehicle);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<DisputeResponse> getAllPendingDisputes() {
        return getDisputesByStatus("PENDING");
    }

    @Transactional(readOnly = true)
    public List<DisputeResponse> getDisputesByStatus(String status) {
        String resolvedStatus = (status == null || status.isBlank()) ? "PENDING" : status.trim().toUpperCase();
        return disputeRepository.findByStatus(resolvedStatus).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DisputeResponse> getMyDisputes(String userEmail) {
        User user = userRepository.findByEmail(userEmail).orElseThrow(() -> new BusinessException("User not found"));
        return disputeRepository.findByRaisedById(user.getId()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public DisputeResponse getDisputeById(Long disputeId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Dispute dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new BusinessException("Dispute not found"));

        Booking booking = dispute.getBooking();
        boolean isAdmin = user.getRole() == UserRole.ADMIN;
        boolean isOwner = booking.getOwner().getId().equals(user.getId());
        boolean isRenter = booking.getRenter().getId().equals(user.getId());

        if (!isAdmin && !isOwner && !isRenter) {
            throw new ForbiddenException("Not authorized to view this dispute");
        }

        return toResponse(dispute);
    }

    private DisputeResponse toResponse(Dispute dispute) {
        Booking booking = dispute.getBooking();
        User raisedBy = dispute.getRaisedBy();
        User owner = booking.getOwner();
        User renter = booking.getRenter();
        User resolvedBy = dispute.getResolvedBy();

        return DisputeResponse.builder()
                .id(dispute.getId())
                .status(dispute.getStatus())
                .reason(dispute.getReason())
                .description(dispute.getDescription())
                .adminResolution(dispute.getAdminResolution())
                .createdAt(dispute.getCreatedAt() != null
                        ? dispute.getCreatedAt().atZone(ZoneId.systemDefault()).toLocalDateTime()
                        : null)
                .resolvedAt(dispute.getResolvedAt())
                .resolvedBy(resolvedBy != null ? DisputeResponse.UserSummary.builder()
                        .id(resolvedBy.getId())
                        .name(resolvedBy.getName())
                        .email(resolvedBy.getEmail())
                        .build() : null)
                .raisedBy(DisputeResponse.UserSummary.builder()
                        .id(raisedBy.getId())
                        .name(raisedBy.getName())
                        .email(raisedBy.getEmail())
                        .build())
                .booking(DisputeResponse.BookingSummary.builder()
                        .id(booking.getId())
                        .bookingCode(booking.getBookingCode())
                        .owner(DisputeResponse.UserSummary.builder().id(owner.getId()).name(owner.getName()).build())
                        .renter(DisputeResponse.UserSummary.builder().id(renter.getId()).name(renter.getName()).build())
                        .vehicle(DisputeResponse.VehicleSummary.builder()
                                .id(booking.getVehicle().getId())
                                .brand(booking.getVehicle().getBrand())
                                .model(booking.getVehicle().getModel())
                                .build())
                        .build())
                .build();
    }
}
