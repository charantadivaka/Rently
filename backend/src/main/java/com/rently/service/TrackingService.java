package com.rently.service;

import com.rently.dto.tracking.GpsPingRequest;
import com.rently.dto.tracking.SosEventDto;
import com.rently.dto.tracking.SosRequest;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Booking;
import com.rently.model.SosEvent;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.SosEventRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrackingService {

    private final BookingRepository bookingRepository;
    private final SosEventRepository sosEventRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final NotificationService notificationService;

    private static final String TRACKING_KEY = "tracking:%d";
    private static final Duration TRACKING_TTL = Duration.ofMinutes(5);

    @Transactional(readOnly = true)
    public void recordPing(GpsPingRequest req, String renterEmail) {
        Booking booking = bookingRepository.findWithParticipantsById(req.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking", req.getBookingId()));

        if (!booking.getRenter().getEmail().equals(renterEmail)) {
            throw new BusinessException("Only the renter can send GPS pings for this booking");
        }

        if (booking.getStatus() != BookingStatus.ACTIVE) {
            throw new BusinessException("Ride is not active");
        }

        // Store latest position in Redis
        Map<String, Object> locationData = new HashMap<>();
        locationData.put("lat", req.getLat());
        locationData.put("lng", req.getLng());
        locationData.put("speed", req.getSpeedKmph());
        locationData.put("timestamp", System.currentTimeMillis());

        String key = String.format(TRACKING_KEY, req.getBookingId());
        try {
            redisTemplate.opsForValue().set(key, locationData, TRACKING_TTL);
        } catch (Exception ex) {
            log.warn("Redis unavailable while storing GPS ping for booking {}: {}", req.getBookingId(), ex.getMessage());
        }

        // Broadcast to WebSocket subscribers (owner watching live)
        messagingTemplate.convertAndSend("/topic/tracking/" + req.getBookingId(), locationData);

        log.debug("GPS ping recorded for booking {}: lat={}, lng={}", req.getBookingId(), req.getLat(), req.getLng());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getLiveLocation(Long bookingId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findWithParticipantsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        if (!isParticipantOrAdmin(booking, user)) {
            throw new ForbiddenException("Not authorized to view live location for this booking");
        }

        String key = String.format(TRACKING_KEY, bookingId);
        Object location;
        try {
            location = redisTemplate.opsForValue().get(key);
        } catch (Exception ex) {
            log.warn("Redis unavailable while fetching live location for booking {}: {}", bookingId, ex.getMessage());
            throw new ResourceNotFoundException("Live location temporarily unavailable for booking " + bookingId);
        }
        if (location == null) {
            throw new ResourceNotFoundException("No live location available for booking " + bookingId);
        }
        if (!(location instanceof Map)) {
            throw new BusinessException("Invalid location data format in cache");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> locationMap = (Map<String, Object>) location;
        return locationMap;
    }

    @Transactional
    public SosEventDto triggerSos(SosRequest req, String userEmail) {
        User triggeredBy = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findWithParticipantsById(req.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking", req.getBookingId()));

        if (!isParticipantOrAdmin(booking, triggeredBy)) {
            throw new ForbiddenException("Only booking participants can trigger SOS for this booking");
        }

        // Check if SOS already active for this booking
        if (sosEventRepository.findByBookingIdAndStatus(req.getBookingId(), "ACTIVE").isPresent()) {
            throw new BusinessException("SOS already active for this booking");
        }

        SosEvent sos = SosEvent.builder()
                .booking(booking)
                .triggeredBy(triggeredBy)
                .lat(req.getLat())
                .lng(req.getLng())
                .address(req.getAddress())
                .description(req.getDescription())
                .status("ACTIVE")
                .build();

        SosEvent saved = sosEventRepository.save(sos);

        // Mark SOS in Redis for instant visibility (never fail SOS if Redis is down)
        try {
            redisTemplate.opsForValue().set("sos:active:" + req.getBookingId(), "true", Duration.ofHours(1));
        } catch (Exception ex) {
            log.warn("Redis unavailable while caching SOS flag for booking {}: {}", req.getBookingId(), ex.getMessage());
        }

        // Alert owner + platform admin via WebSocket
        messagingTemplate.convertAndSend("/topic/sos/" + req.getBookingId(), Map.of(
                "bookingId", req.getBookingId(),
                "lat", req.getLat(),
                "lng", req.getLng(),
                "triggeredBy", triggeredBy.getName(),
                "status", "ACTIVE"
        ));

        // Send SMS to emergency contact; mark notified only when delivery succeeds
        String emergencyPhone = triggeredBy.getEmergencyContactPhone();
        if (emergencyPhone != null && !emergencyPhone.isBlank()) {
            boolean notified = notificationService.sendSosSmS(
                    emergencyPhone,
                    triggeredBy.getEmergencyContactName(),
                    triggeredBy.getName(),
                    req.getLat(), req.getLng()
            );
            if (notified) {
                saved.setEmergencyContactNotified(true);
                saved = sosEventRepository.save(saved);
            }
        }

        log.warn("🆘 SOS triggered by {} for booking {}", triggeredBy.getName(), req.getBookingId());
        return SosEventDto.fromEntity(saved);
    }

    @Transactional
    public void resolveSos(Long sosId, String adminEmail) {
        SosEvent sos = sosEventRepository.findById(sosId)
                .orElseThrow(() -> new ResourceNotFoundException("SosEvent", sosId));

        sos.setStatus("RESOLVED");
        sos.setResolvedAt(LocalDateTime.now());
        sosEventRepository.save(sos);

        if (sos.getBooking() != null) {
            // Remove from Redis
            try {
                redisTemplate.delete("sos:active:" + sos.getBooking().getId());
            } catch (Exception ex) {
                log.warn("Redis unavailable while clearing SOS flag for booking {}: {}", sos.getBooking().getId(), ex.getMessage());
            }

            messagingTemplate.convertAndSend("/topic/sos/" + sos.getBooking().getId(),
                    Map.of("bookingId", sos.getBooking().getId(), "status", "RESOLVED"));
        }
    }

    private boolean isParticipantOrAdmin(Booking booking, User user) {
        return user.getRole() == UserRole.ADMIN
                || booking.getRenter().getId().equals(user.getId())
                || booking.getOwner().getId().equals(user.getId());
    }
}
