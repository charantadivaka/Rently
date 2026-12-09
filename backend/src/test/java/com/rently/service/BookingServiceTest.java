package com.rently.service;

import com.rently.dto.booking.BookingRequest;
import com.rently.dto.booking.BookingResponse;
import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.VehicleType;
import com.rently.repository.BookingRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleAvailabilityRepository;
import com.rently.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private VehicleAvailabilityRepository vehicleAvailabilityRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ChatService chatService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private BookingService bookingService;

    private User renter;
    private User owner;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        renter = User.builder().id(1L).email("renter@test.com").name("Renter").build();
        owner = User.builder().id(2L).email("owner@test.com").name("Owner").build();
        
        vehicle = Vehicle.builder()
                .id(1L)
                .owner(owner)
                .vehicleType(VehicleType.CAR)
                .basePricePerHour(new BigDecimal("100.00"))
                .securityDeposit(new BigDecimal("500.00"))
                .available(true)
                .mediaList(new ArrayList<>())
                .build();
    }

    @Test
    void testCreateBookingSuccess() {
        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        req.setStartTime(LocalDateTime.now().plusDays(1).with(java.time.temporal.ChronoField.DAY_OF_WEEK, 3)); // Wednesday
        req.setEndTime(req.getStartTime().plusHours(2));
        req.setPickupLocation("Loc A");
        req.setDropoffLocation("Loc B");

        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(renter));
        when(vehicleRepository.findByIdForUpdate(anyLong())).thenReturn(Optional.of(vehicle));
        when(vehicleAvailabilityRepository.existsBlockedWindow(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(false);
        when(bookingRepository.existsConflictingBooking(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class), anyList()))
                .thenReturn(false);

        Booking savedBooking = Booking.builder()
                .id(1L)
                .bookingCode("RNT-TEST")
                .vehicle(vehicle)
                .owner(owner)
                .renter(renter)
                .status(BookingStatus.PENDING)
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .totalHours(new BigDecimal("2.00"))
                .baseAmount(new BigDecimal("200.00"))
                .platformFee(new BigDecimal("30.00"))
                .securityDeposit(new BigDecimal("500.00"))
                .totalAmount(new BigDecimal("730.00")) // 200 base + 30 fee + 500 deposit
                .build();
                
        when(bookingRepository.save(any(Booking.class))).thenReturn(savedBooking);

        BookingResponse result = bookingService.createBooking(req, "renter@test.com");

        assertNotNull(result);
        assertEquals("PENDING", result.getStatus());
        verify(bookingRepository, times(1)).save(any(Booking.class));
        verify(chatService, times(1)).createRoomForBooking(any(Booking.class));
        verify(notificationService, times(1)).notifyNewBooking(any(Booking.class));
    }

    @Test
    void testCreateBookingConflict() {
        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        req.setStartTime(LocalDateTime.now().plusDays(1));
        req.setEndTime(req.getStartTime().plusHours(2));
        
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(renter));
        when(vehicleRepository.findByIdForUpdate(anyLong())).thenReturn(Optional.of(vehicle));
        when(vehicleAvailabilityRepository.existsBlockedWindow(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(false);

        when(bookingRepository.existsConflictingBooking(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class), anyList()))
                .thenReturn(true);

        BusinessException exception = assertThrows(BusinessException.class, () -> 
            bookingService.createBooking(req, "renter@test.com"));
            
        assertTrue(exception.getMessage().contains("Vehicle is already booked"));
    }

    @Test
    void testCreateBookingBlockedByOwner() {
        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        req.setStartTime(LocalDateTime.now().plusDays(1));
        req.setEndTime(req.getStartTime().plusHours(2));

        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(renter));
        when(vehicleRepository.findByIdForUpdate(anyLong())).thenReturn(Optional.of(vehicle));
        when(vehicleAvailabilityRepository.existsBlockedWindow(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(true);

        BusinessException exception = assertThrows(BusinessException.class, () ->
                bookingService.createBooking(req, "renter@test.com"));

        assertTrue(exception.getMessage().contains("blocked by the owner"));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void testCreateBookingRejectsEqualStartAndEndTime() {
        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        LocalDateTime time = LocalDateTime.now().plusDays(1);
        req.setStartTime(time);
        req.setEndTime(time);

        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(renter));
        when(vehicleRepository.findByIdForUpdate(anyLong())).thenReturn(Optional.of(vehicle));

        BusinessException exception = assertThrows(BusinessException.class, () ->
                bookingService.createBooking(req, "renter@test.com"));

        assertTrue(exception.getMessage().contains("Start time must be before end time"));
    }
}
