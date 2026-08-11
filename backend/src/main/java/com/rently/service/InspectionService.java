package com.rently.service;

import com.rently.exception.BusinessException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Booking;
import com.rently.model.Inspection;
import com.rently.model.InspectionMedia;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.repository.BookingRepository;
import com.rently.repository.InspectionRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionService {

    private final InspectionRepository inspectionRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    private static final String UPLOAD_DIR = "uploads/inspections";

    @Transactional
    public Inspection submitInspection(Long bookingId, String inspectionType,
                                        String notes, boolean damageFound,
                                        List<MultipartFile> files,
                                        String userEmail) throws IOException {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        // Validate user is part of booking
        boolean isOwner = booking.getOwner().getId().equals(user.getId());
        boolean isRenter = booking.getRenter().getId().equals(user.getId());
        if (!isOwner && !isRenter) {
            throw new BusinessException("Not authorized for this booking");
        }

        // Validate state
        if ("PRE".equals(inspectionType) && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessException("Pre-inspection only allowed for CONFIRMED bookings");
        }
        if ("POST".equals(inspectionType) && booking.getStatus() != BookingStatus.ACTIVE) {
            throw new BusinessException("Post-inspection only allowed for ACTIVE bookings");
        }

        // Check no duplicate
        if (inspectionRepository.findByBookingIdAndInspectionType(bookingId, inspectionType).isPresent()) {
            throw new BusinessException(inspectionType + " inspection already submitted for this booking");
        }

        Inspection inspection = Inspection.builder()
                .booking(booking)
                .inspectionType(inspectionType)
                .submittedBy(user)
                .notes(notes)
                .damageFound(damageFound)
                .build();

        // Save media files
        Path uploadPath = Paths.get(UPLOAD_DIR, bookingId.toString());
        Files.createDirectories(uploadPath);

        for (MultipartFile file : files) {
            String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "inspection-file";
            String filename = UUID.randomUUID() + "_" + originalName.replaceAll("\\s+", "_");
            Path filePath = uploadPath.resolve(filename);
            file.transferTo(filePath.toFile());

            InspectionMedia media = InspectionMedia.builder()
                    .inspection(inspection)
                    .url("/api/uploads/inspections/" + bookingId + "/" + filename)
                    .mediaType(file.getContentType() != null && file.getContentType().startsWith("video") ? "VIDEO" : "IMAGE")
                    .build();
            inspection.getMediaList().add(media);
        }

        Inspection saved = inspectionRepository.save(inspection);

        // If POST inspection found damage, raise dispute flag on booking
        if ("POST".equals(inspectionType) && damageFound) {
            booking.setStatus(BookingStatus.DISPUTED);
            bookingRepository.save(booking);
            log.warn("Damage found in post inspection for booking {}. Status set to DISPUTED.", bookingId);
        }

        return saved;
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
            throw new BusinessException("Not a participant in this booking");
        }

        inspectionRepository.save(inspection);
        log.info("Inspection {} signed by {}", inspectionId, user.getName());
    }

    public List<Inspection> getBookingInspections(Long bookingId, String userEmail) {
        User user = userRepository.findByEmail(userEmail).orElseThrow(() -> new BusinessException("User not found"));
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        boolean isParticipant = booking.getOwner().getId().equals(user.getId())
                || booking.getRenter().getId().equals(user.getId());
        if (!isParticipant) throw new BusinessException("Access denied");

        return inspectionRepository.findByBookingId(bookingId);
    }
}
