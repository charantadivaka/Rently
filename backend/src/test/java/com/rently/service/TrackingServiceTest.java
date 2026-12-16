package com.rently.service;

import com.rently.dto.tracking.GpsPingRequest;
import com.rently.dto.tracking.SosEventDto;
import com.rently.dto.tracking.SosRequest;
import com.rently.exception.ForbiddenException;
import com.rently.model.Booking;
import com.rently.model.SosEvent;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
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
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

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

    private User renter;
    private User outsider;
    private Booking booking;

    @BeforeEach
    void setUp() {
        renter = User.builder().id(1L).name("Renter").email("renter@test.com").role(UserRole.RENTER).build();
        User owner = User.builder().id(2L).name("Owner").email("owner@test.com").role(UserRole.OWNER).build();
        outsider = User.builder().id(3L).email("outsider@test.com").role(UserRole.RENTER).build();
        booking = Booking.builder().id(10L).renter(renter).owner(owner).status(BookingStatus.ACTIVE).build();
    }

    @Test
    void getLiveLocationShouldRejectNonParticipant() {
        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(bookingRepository.findWithParticipantsById(10L)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> trackingService.getLiveLocation(10L, "outsider@test.com"));
    }

    @Test
    void triggerSosShouldRejectNonParticipant() {
        SosRequest req = new SosRequest();
        req.setBookingId(10L);
        req.setLat(new BigDecimal("12.9716"));
        req.setLng(new BigDecimal("77.5946"));

        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(bookingRepository.findWithParticipantsById(10L)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> trackingService.triggerSos(req, "outsider@test.com"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void triggerSosShouldPersistAndBroadcastWithoutDeadSosRedisWrite() {
        SosRequest req = new SosRequest();
        req.setBookingId(10L);
        req.setLat(new BigDecimal("12.9716"));
        req.setLng(new BigDecimal("77.5946"));

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findWithParticipantsById(10L)).thenReturn(Optional.of(booking));
        when(sosEventRepository.findByBookingIdAndStatus(10L, "ACTIVE")).thenReturn(Optional.empty());
        when(sosEventRepository.save(any(SosEvent.class))).thenAnswer(inv -> {
            SosEvent s = inv.getArgument(0);
            s.setId(55L);
            return s;
        });

        SosEventDto dto = trackingService.triggerSos(req, "renter@test.com");

        assertEquals(55L, dto.getId());
        assertEquals("ACTIVE", dto.getStatus());
        verify(messagingTemplate).convertAndSend(eq("/topic/sos/10"), any(Map.class));
        verifyNoInteractions(redisTemplate);
    }

    @Test
    void recordPingShouldStillBroadcastWhenRedisIsDown() {
        GpsPingRequest req = new GpsPingRequest();
        req.setBookingId(10L);
        req.setLat(new BigDecimal("12.9716"));
        req.setLng(new BigDecimal("77.5946"));

        when(bookingRepository.findWithParticipantsById(10L)).thenReturn(Optional.of(booking));
        when(redisTemplate.opsForValue()).thenThrow(new RedisConnectionFailureException("Redis down"));

        trackingService.recordPing(req, "renter@test.com");

        verify(messagingTemplate).convertAndSend(eq("/topic/tracking/10"), any(Map.class));
    }

    @Test
    void readMethodsDeclareReadOnlyTransactions() throws NoSuchMethodException {
        org.springframework.transaction.annotation.Transactional recordPingTx =
                TrackingService.class.getMethod("recordPing", GpsPingRequest.class, String.class)
                        .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        org.springframework.transaction.annotation.Transactional liveLocTx =
                TrackingService.class.getMethod("getLiveLocation", Long.class, String.class)
                        .getAnnotation(org.springframework.transaction.annotation.Transactional.class);

        assertNotNull(recordPingTx);
        assertTrue(recordPingTx.readOnly());
        assertNotNull(liveLocTx);
        assertTrue(liveLocTx.readOnly());
    }

    @Test
    void triggerSosMarksEmergencyContactNotifiedOnlyWhenSmsSucceeds() {
        renter.setEmergencyContactPhone("+919876543210");
        renter.setEmergencyContactName("Emergency Contact");

        SosRequest req = new SosRequest();
        req.setBookingId(10L);
        req.setLat(new BigDecimal("12.9716"));
        req.setLng(new BigDecimal("77.5946"));

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findWithParticipantsById(10L)).thenReturn(Optional.of(booking));
        when(sosEventRepository.findByBookingIdAndStatus(10L, "ACTIVE")).thenReturn(Optional.empty());
        when(sosEventRepository.save(any(SosEvent.class))).thenAnswer(inv -> {
            SosEvent s = inv.getArgument(0);
            s.setId(55L);
            return s;
        });

        when(notificationService.sendSosSmS(
                eq("+919876543210"), eq("Emergency Contact"), eq("Renter"), any(), any()))
                .thenReturn(false);

        SosEventDto failedSmsDto = trackingService.triggerSos(req, "renter@test.com");
        assertFalse(failedSmsDto.isEmergencyContactNotified());
        verify(sosEventRepository, times(1)).save(any(SosEvent.class));

        when(notificationService.sendSosSmS(
                eq("+919876543210"), eq("Emergency Contact"), eq("Renter"), any(), any()))
                .thenReturn(true);

        SosEventDto succeededSmsDto = trackingService.triggerSos(req, "renter@test.com");
        assertTrue(succeededSmsDto.isEmergencyContactNotified());
        verify(sosEventRepository, times(3)).save(any(SosEvent.class));
    }

    @Test
    void clearTrackingCacheDeletesRedisKeyAndIgnoresRedisDown() {
        trackingService.clearTrackingCache(10L);
        verify(redisTemplate).delete("tracking:10");

        when(redisTemplate.delete("tracking:11")).thenThrow(new RedisConnectionFailureException("Redis down"));
        assertDoesNotThrow(() -> trackingService.clearTrackingCache(11L));
    }
}
