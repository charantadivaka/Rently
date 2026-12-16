package com.rently.service;

import com.rently.dto.booking.BookingRequest;
import com.rently.dto.booking.BookingResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Booking;
import com.rently.model.Payment;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.VehicleMedia;
import com.rently.model.enums.BookingStatus;
import com.rently.repository.BookingRepository;
import com.rently.repository.InspectionRepository;
import com.rently.repository.PaymentRepository;
import com.rently.repository.ReviewRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleAvailabilityRepository;
import com.rently.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private static final BigDecimal PLATFORM_FEE_PERCENT = new BigDecimal("0.15"); // 15%

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final VehicleAvailabilityRepository vehicleAvailabilityRepository;
    private final InspectionRepository inspectionRepository;
    private final PaymentRepository paymentRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ChatService chatService;
    private final NotificationService notificationService;
    private final PaymentService paymentService;
    private final TrackingService trackingService;

    @Transactional
    public BookingResponse createBooking(BookingRequest req, String renterEmail) {
        User renter = userRepository.findByEmail(renterEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Vehicle vehicle = vehicleRepository.findByIdForUpdate(req.getVehicleId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", req.getVehicleId()));

        if (!vehicle.isAvailable()) {
            throw new BusinessException("Vehicle is not available for rental");
        }

        if (vehicle.getOwner().getId().equals(renter.getId())) {
            throw new BusinessException("Cannot book your own vehicle");
        }

        if (!req.getStartTime().isBefore(req.getEndTime())) {
            throw new BusinessException("Start time must be before end time");
        }

        if (vehicleAvailabilityRepository.existsBlockedWindow(
                vehicle.getId(), req.getStartTime(), req.getEndTime())) {
            throw new BusinessException("Vehicle is blocked by the owner for the selected time slot");
        }

        if (bookingRepository.existsConflictingBooking(
                vehicle.getId(), req.getStartTime(), req.getEndTime(), 
                java.util.List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.ACTIVE))) {
            throw new BusinessException("Vehicle is already booked for the selected time slot");
        }

        // Validate minimum duration and calculate pricing
        long minutes = Duration.between(req.getStartTime(), req.getEndTime()).toMinutes();
        if (minutes < 30) {
            throw new BusinessException("Minimum booking duration is 30 minutes");
        }
        BigDecimal hours = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        BigDecimal baseAmount = vehicle.getBasePricePerHour().multiply(hours).setScale(2, RoundingMode.HALF_UP);

        // Surge Pricing: Add 15% if any spanned calendar day falls on a weekend
        if (spansWeekend(req.getStartTime(), req.getEndTime())) {
            BigDecimal surgeMultiplier = new BigDecimal("1.15");
            baseAmount = baseAmount.multiply(surgeMultiplier).setScale(2, RoundingMode.HALF_UP);
            log.info("Surge pricing applied for weekend booking: {}", vehicle.getId());
        }

        BigDecimal platformFee = baseAmount.multiply(PLATFORM_FEE_PERCENT).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = baseAmount.add(platformFee).add(vehicle.getSecurityDeposit());

        Booking booking = Booking.builder()
                .bookingCode(generateBookingCode())
                .vehicle(vehicle)
                .renter(renter)
                .owner(vehicle.getOwner())
                .status(BookingStatus.PENDING)
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .totalHours(hours)
                .baseAmount(baseAmount)
                .platformFee(platformFee)
                .securityDeposit(vehicle.getSecurityDeposit())
                .totalAmount(totalAmount)
                .ownerPayout(baseAmount.subtract(platformFee).setScale(2, RoundingMode.HALF_UP))
                .pickupLocation(req.getPickupLocation())
                .dropoffLocation(req.getDropoffLocation())
                .build();

        Booking saved = bookingRepository.save(booking);

        // Create chat room for this booking
        chatService.createRoomForBooking(saved);

        // Notify owner
        notificationService.notifyNewBooking(saved);

        log.info("Booking created: {} for vehicle {} by renter {}", saved.getBookingCode(), vehicle.getId(),
                renter.getId());
        return toResponse(saved);
    }

    @Transactional
    public BookingResponse confirmBooking(Long bookingId, String ownerEmail) {
        Booking booking = getAndValidateOwnerAccess(bookingId, ownerEmail);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException("Booking is not in PENDING state");
        }
        if (paymentRepository.findByBookingIdAndPaymentTypeAndStatus(bookingId, "BOOKING", "SUCCESS").isEmpty()) {
            throw new BusinessException("Booking cannot be confirmed before payment is completed");
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        Booking updated = bookingRepository.save(booking);
        notificationService.notifyBookingConfirmed(updated);
        return toResponse(updated);
    }

    @Transactional
    public BookingResponse startRide(Long bookingId, String renterEmail) {
        Booking booking = getAndValidateRenterAccess(bookingId, renterEmail);
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessException("Booking must be CONFIRMED before starting ride");
        }
        if (paymentRepository.findByBookingIdAndPaymentTypeAndStatus(bookingId, "BOOKING", "SUCCESS").isEmpty()) {
            throw new BusinessException("Payment must be completed before starting the ride");
        }
        if (LocalDateTime.now().isBefore(booking.getStartTime())) {
            throw new BusinessException("Cannot start ride before the scheduled start time");
        }
        if (!inspectionRepository.existsByBookingIdAndInspectionType(bookingId, "PRE")) {
            throw new BusinessException("Pre-ride inspection must be submitted before starting the ride");
        }
        booking.setStatus(BookingStatus.ACTIVE);
        Booking updated = bookingRepository.save(booking);
        notificationService.notifyRideStarted(updated);
        return toResponse(updated);
    }

    @Transactional
    public BookingResponse completeRide(Long bookingId, String ownerEmail) {
        Booking booking = getAndValidateOwnerAccess(bookingId, ownerEmail);
        if (booking.getStatus() != BookingStatus.ACTIVE) {
            throw new BusinessException("Booking must be ACTIVE to complete");
        }
        if (!inspectionRepository.existsByBookingIdAndInspectionType(bookingId, "POST")) {
            throw new BusinessException("Post-ride inspection must be submitted before completing the ride");
        }
        booking.setStatus(BookingStatus.COMPLETED);
        Booking updated = bookingRepository.save(booking);

        // Update vehicle stats
        Vehicle vehicle = updated.getVehicle();
        vehicle.setTotalTrips(vehicle.getTotalTrips() + 1);
        vehicleRepository.save(vehicle);

        trackingService.clearTrackingCache(bookingId);
        notificationService.notifyRideCompleted(updated);
        return toResponse(updated);
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId, String userEmail, String reason) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        boolean isRenter = booking.getRenter().getId().equals(user.getId());
        boolean isOwner = booking.getOwner().getId().equals(user.getId());

        if (!isRenter && !isOwner) {
            throw new ForbiddenException("Not authorized to cancel this booking");
        }

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new BusinessException("Booking is already cancelled");
        }

        if (booking.getStatus() == BookingStatus.ACTIVE || booking.getStatus() == BookingStatus.COMPLETED) {
            throw new BusinessException("Cannot cancel a booking that is ACTIVE or COMPLETED");
        }

        if (booking.getStatus() == BookingStatus.CONFIRMED
                && paymentRepository.findByBookingIdAndPaymentTypeAndStatus(bookingId, "BOOKING", "SUCCESS").isPresent()) {
            log.info("Processing refund for confirmed booking {}...", bookingId);
            try {
                paymentService.refundPayment(bookingId);
            } catch (Exception e) {
                log.error("Refund failed for booking {}", bookingId, e);
                throw new BusinessException("Cannot cancel booking because refund failed: " + e.getMessage());
            }
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancellationReason(reason);
        booking.setCancelledAt(LocalDateTime.now());
        Booking saved = bookingRepository.save(booking);
        trackingService.clearTrackingCache(bookingId);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<BookingResponse> getRenterBookings(String email, Pageable pageable) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new BusinessException("User not found"));
        Page<Booking> page = bookingRepository.findByRenterIdOrderByCreatedAtDesc(user.getId(), pageable);
        java.util.Map<Long, java.util.Set<String>> reviewedTypes = resolveReviewedTypesByBooking(user.getId(), page.getContent());
        return page.map(b -> toResponse(b, user.getId(), reviewedTypes.getOrDefault(b.getId(), java.util.Set.of())));
    }

    @Transactional(readOnly = true)
    public Page<BookingResponse> getOwnerBookings(String email, Pageable pageable) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new BusinessException("User not found"));
        Page<Booking> page = bookingRepository.findByOwnerIdOrderByCreatedAtDesc(user.getId(), pageable);
        java.util.Map<Long, java.util.Set<String>> reviewedTypes = resolveReviewedTypesByBooking(user.getId(), page.getContent());
        return page.map(b -> toResponse(b, user.getId(), reviewedTypes.getOrDefault(b.getId(), java.util.Set.of())));
    }

    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long bookingId, String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new BusinessException("User not found"));
        Booking booking = getAndValidateAccess(bookingId, user.getId());
        java.util.Map<Long, java.util.Set<String>> reviewedTypes = resolveReviewedTypesByBooking(user.getId(), java.util.List.of(booking));
        return toResponse(booking, user.getId(), reviewedTypes.getOrDefault(booking.getId(), java.util.Set.of()));
    }

    private java.util.Map<Long, java.util.Set<String>> resolveReviewedTypesByBooking(Long userId, java.util.List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.List<Long> bookingIds = bookings.stream().map(Booking::getId).toList();
        java.util.Map<Long, java.util.Set<String>> map = new java.util.HashMap<>();
        for (Object[] row : reviewRepository.findSubmittedReviewTypes(userId, bookingIds)) {
            Long id = (Long) row[0];
            String reviewType = (String) row[1];
            map.computeIfAbsent(id, k -> new java.util.HashSet<>()).add(reviewType);
        }
        return map;
    }

    // --- Helpers ---

    private Booking getAndValidateOwnerAccess(Long bookingId, String ownerEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
        User owner = userRepository.findByEmail(ownerEmail).orElseThrow(() -> new BusinessException("User not found"));
        if (!booking.getOwner().getId().equals(owner.getId())) {
            throw new ForbiddenException("Not authorized for this booking");
        }
        return booking;
    }

    private Booking getAndValidateRenterAccess(Long bookingId, String renterEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
        User renter = userRepository.findByEmail(renterEmail).orElseThrow(() -> new BusinessException("User not found"));
        if (!booking.getRenter().getId().equals(renter.getId())) {
            throw new ForbiddenException("Not authorized for this booking");
        }
        return booking;
    }

    private Booking getAndValidateAccess(Long bookingId, Long userId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
        boolean isRenter = booking.getRenter().getId().equals(userId);
        boolean isOwner = booking.getOwner().getId().equals(userId);
        if (!isRenter && !isOwner) {
            throw new ForbiddenException("Not authorized for this booking");
        }
        return booking;
    }

    private boolean spansWeekend(LocalDateTime start, LocalDateTime end) {
        java.time.LocalDate current = start.toLocalDate();
        java.time.LocalDate endDate = end.toLocalDate();
        while (!current.isAfter(endDate)) {
            java.time.DayOfWeek day = current.getDayOfWeek();
            if (day == java.time.DayOfWeek.SATURDAY || day == java.time.DayOfWeek.SUNDAY) {
                return true;
            }
            current = current.plusDays(1);
        }
        return false;
    }

    private String generateBookingCode() {
        return "RNT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private BookingResponse toResponse(Booking b) {
        return toResponse(b, null, java.util.Set.of());
    }

    private BookingResponse toResponse(Booking b, Long viewerUserId, java.util.Set<String> submittedTypes) {
        String primaryImg = b.getVehicle().getMediaList().stream()
                .filter(VehicleMedia::isPrimary).map(VehicleMedia::getUrl)
                .findFirst().orElse(null);

        boolean surgeApplied = false;
        BigDecimal expectedBase = b.getVehicle().getBasePricePerHour().multiply(b.getTotalHours()).setScale(2, RoundingMode.HALF_UP);
        if (b.getBaseAmount().compareTo(expectedBase) > 0) {
            surgeApplied = true;
        }

        boolean hasReviewedVehicle = submittedTypes.contains("RENTER_TO_VEHICLE");
        boolean isOwnerViewer = viewerUserId != null && b.getOwner().getId().equals(viewerUserId);
        boolean hasReviewedUser = isOwnerViewer
                ? submittedTypes.contains("OWNER_TO_RENTER")
                : submittedTypes.contains("RENTER_TO_OWNER");
        boolean hasReviewed = isOwnerViewer
                ? hasReviewedUser
                : (hasReviewedVehicle && hasReviewedUser);

        return BookingResponse.builder()
                .id(b.getId())
                .bookingCode(b.getBookingCode())
                .status(b.getStatus().name())
                .startTime(b.getStartTime())
                .endTime(b.getEndTime())
                .totalHours(b.getTotalHours())
                .baseAmount(b.getBaseAmount())
                .platformFee(b.getPlatformFee())
                .securityDeposit(b.getSecurityDeposit())
                .totalAmount(b.getTotalAmount())
                .ownerPayout(b.getOwnerPayout())
                .pickupLocation(b.getPickupLocation())
                .surgePriceApplied(surgeApplied)
                .hasReviewed(hasReviewed)
                .hasReviewedVehicle(hasReviewedVehicle)
                .hasReviewedUser(hasReviewedUser)
                .vehicle(BookingResponse.VehicleSummary.builder()
                        .id(b.getVehicle().getId())
                        .brand(b.getVehicle().getBrand())
                        .model(b.getVehicle().getModel())
                        .vehicleType(b.getVehicle().getVehicleType().name())
                        .primaryImageUrl(primaryImg)
                        .build())
                .owner(BookingResponse.UserSummary.builder()
                        .id(b.getOwner().getId())
                        .name(b.getOwner().getName())
                        .profilePicUrl(b.getOwner().getProfilePicUrl())
                        .avgRating(b.getOwner().getAvgRating() != null ? b.getOwner().getAvgRating().doubleValue() : 0.0)
                        .build())
                .renter(BookingResponse.UserSummary.builder()
                        .id(b.getRenter().getId())
                        .name(b.getRenter().getName())
                        .profilePicUrl(b.getRenter().getProfilePicUrl())
                        .avgRating(b.getRenter().getAvgRating() != null ? b.getRenter().getAvgRating().doubleValue() : 0.0)
                        .build())
                .build();
    }
}
