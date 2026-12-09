package com.rently.service;

import com.rently.dto.tracking.SosRequest;
import com.rently.exception.ForbiddenException;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.SosEventRepository;
import com.rently.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrackingServiceTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private SosEventRepository sosEventRepository;
    @Mock private UserRepository userRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private TrackingService trackingService;

    private User outsider;
    private Booking booking;

    @BeforeEach
    void setUp() {
        User renter = User.builder().id(1L).email("renter@test.com").role(UserRole.RENTER).build();
        User owner = User.builder().id(2L).email("owner@test.com").role(UserRole.OWNER).build();
        outsider = User.builder().id(3L).email("outsider@test.com").role(UserRole.RENTER).build();
        booking = Booking.builder().id(10L).renter(renter).owner(owner).build();
    }

    @Test
    void getLiveLocationShouldRejectNonParticipant() {
        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> trackingService.getLiveLocation(10L, "outsider@test.com"));
    }

    @Test
    void triggerSosShouldRejectNonParticipant() {
        SosRequest req = new SosRequest();
        req.setBookingId(10L);
        req.setLat(new BigDecimal("12.9716"));
        req.setLng(new BigDecimal("77.5946"));

        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> trackingService.triggerSos(req, "outsider@test.com"));
    }
}
