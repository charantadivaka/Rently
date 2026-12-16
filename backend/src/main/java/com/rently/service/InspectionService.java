package com.rently.service;

import com.rently.dto.inspection.InspectionResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Booking;
import com.rently.model.Dispute;
import com.rently.model.Inspection;
import com.rently.model.InspectionMedia;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.InspectionRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionService {

    private static final long MAX_INSPECTION_FILE_BYTES = 15L * 1024 * 1024;

    private final InspectionRepository inspectionRepository;
    private final BookingRepository bookingRepository;
    private final DisputeRepository disputeRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    @Transactional
    public Inspection submitInspection(Long bookingId, String inspectionType,
                                        String notes, boolean damageFound,
                                        List<MultipartFile> files,
                                        String userEmail) {
        if (files == null || files.isEmpty()) {
            throw new BusinessException("At least one inspection photo or video is required");
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        // Validate user is part of booking
        boolean isOwner = booking.getOwner().getId().equals(user.getId());
        boolean isRenter = booking.getRenter().getId().equals(user.getId());
        if (!isOwner && !isRenter) {
            throw new ForbiddenException("Not authorized for this booking");
        }

        // Validate state
        if ("PRE".equals(inspectionType) && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessException("Pre-inspection only allowed for CONFIRMED bookings");
        }
        if ("POST".equals(inspectionType) && booking.getStatus() != BookingStatus.ACTIVE) {
            throw new BusinessException("Post-inspection only allowed for ACTIVE bookings");
        }
        if (!"PRE".equals(inspectionType) && !"POST".equals(inspectionType)) {
            throw new BusinessException("Invalid inspection type: " + inspectionType);
        }

        // Check no duplicate submission by the same participant for this inspection stage
        if (inspectionRepository.existsByBookingIdAndInspectionTypeAndSubmittedById(
                bookingId, inspectionType, user.getId())) {
            throw new BusinessException("You have already submitted a " + inspectionType + " inspection for this booking");
        }

        Inspection inspection = Inspection.builder()
                .booking(booking)
                .inspectionType(inspectionType)
                .submittedBy(user)
                .notes(notes)
                .damageFound(damageFound)
                .ownerSigned(isOwner)
                .renterSigned(isRenter)
                .build();

        for (MultipartFile file : files) {
            String filename = fileStorageService.storeFile(
                    file, "inspections/" + bookingId, FileStorageService.INSPECTION_TYPES, MAX_INSPECTION_FILE_BYTES, null);

            InspectionMedia media = InspectionMedia.builder()
                    .inspection(inspection)
                    .url("/api/v1/inspections/files/" + bookingId + "/" + filename)
                    .mediaType(file.getContentType() != null && file.getContentType().startsWith("video") ? "VIDEO" : "IMAGE")
                    .build();
            inspection.getMediaList().add(media);
        }

        Inspection saved = inspectionRepository.save(inspection);

        // If POST inspection found damage, raise dispute flag on booking & create pending damage dispute
        if ("POST".equals(inspectionType) && damageFound) {
            booking.setStatus(BookingStatus.DISPUTED);
            bookingRepository.save(booking);
            boolean hasOpenDamageDispute = disputeRepository.findByBookingId(bookingId).stream()
                    .anyMatch(d -> "DAMAGE".equalsIgnoreCase(d.getType())
                            && !"RESOLVED".equalsIgnoreCase(d.getStatus())
                            && !"REJECTED".equalsIgnoreCase(d.getStatus()));
            if (!hasOpenDamageDispute) {
                User againstUser = isRenter ? booking.getOwner() : booking.getRenter();
                disputeRepository.save(Dispute.builder()
                        .booking(booking)
                        .raisedBy(user)
                        .againstUser(againstUser)
                        .type("DAMAGE")
                        .reason("VEHICLE_DAMAGE")
                        .description(notes != null && !notes.isBlank()
                                ? notes
                                : "Damage flagged during post-ride inspection")
                        .status("PENDING")
                        .build());
            }
            log.warn("Damage found in post inspection for booking {}. Status set to DISPUTED.", bookingId);
        }

        return saved;
    }

    public Resource loadInspectionFile(Long bookingId, String filename, String requesterEmail) {
        User requester = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() -> new BusinessException("User not found"));
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        boolean isParticipant = booking.getOwner().getId().equals(requester.getId())
                || booking.getRenter().getId().equals(requester.getId());
        if (!isParticipant && requester.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("Not authorized to access this inspection file");
        }
        return fileStorageService.loadFile("inspections/" + bookingId, filename);
    }

    @Transactional
    public void signInspection(Long inspectionId, String userEmail) {
        Inspection inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Inspection", inspectionId));

        User user = userRepository.findByEmail(userEmail).orElseThrow(() -> new BusinessException("User not found"));
        Booking booking = inspection.getBooking();

        if (booking.getOwner().getId().equals(user.getId())) {
            inspection.setOwnerSigned(true);
        } else if (booking.getRenter().getId().equals(user.getId())) {
            inspection.setRenterSigned(true);
        } else {
            throw new ForbiddenException("Not a participant in this booking");
        }

        inspectionRepository.save(inspection);
        log.info("Inspection {} signed by {}", inspectionId, user.getName());
    }

    @Transactional(readOnly = true)
    public List<InspectionResponse> getBookingInspections(Long bookingId, String userEmail) {
        User user = userRepository.findByEmail(userEmail).orElseThrow(() -> new BusinessException("User not found"));
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        boolean isParticipant = booking.getOwner().getId().equals(user.getId())
                || booking.getRenter().getId().equals(user.getId());
        if (!isParticipant && user.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("Access denied");
        }

        return inspectionRepository.findByBookingId(bookingId).stream()
                .map(InspectionResponse::fromEntity)
                .toList();
    }
}
