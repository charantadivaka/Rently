package com.rently.service;

import com.rently.dto.booking.BookingRequest;
import com.rently.dto.booking.BookingResponse;
import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.Inspection;
import com.rently.model.Payment;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.VehicleType;
import com.rently.repository.BookingRepository;
import com.rently.repository.InspectionRepository;
import com.rently.repository.PaymentRepository;
import com.rently.repository.ReviewRepository;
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
    private InspectionRepository inspectionRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ChatService chatService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private PaymentService paymentService;

    @Mock
    private TrackingService trackingService;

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

    @Test
    void testCreateBookingRejectsDurationUnder30Minutes() {
        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        LocalDateTime start = LocalDateTime.now().plusDays(1);
        req.setStartTime(start);
        req.setEndTime(start.plusMinutes(20));

        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(renter));
        when(vehicleRepository.findByIdForUpdate(anyLong())).thenReturn(Optional.of(vehicle));
        when(vehicleAvailabilityRepository.existsBlockedWindow(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(false);
        when(bookingRepository.existsConflictingBooking(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class), anyList()))
                .thenReturn(false);

        BusinessException exception = assertThrows(BusinessException.class, () ->
                bookingService.createBooking(req, "renter@test.com"));

        assertTrue(exception.getMessage().contains("Minimum booking duration is 30 minutes"));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void testConfirmBookingSucceedsAndNotifiesRenter() {
        Booking pending = Booking.builder()
                .id(5L)
                .bookingCode("RNT-CONF")
                .vehicle(vehicle)
                .owner(owner)
                .renter(renter)
                .status(BookingStatus.PENDING)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(2))
                .totalHours(new BigDecimal("2.00"))
                .baseAmount(new BigDecimal("200.00"))
                .platformFee(new BigDecimal("30.00"))
                .securityDeposit(new BigDecimal("500.00"))
                .totalAmount(new BigDecimal("730.00"))
                .build();

        when(bookingRepository.findById(5L)).thenReturn(Optional.of(pending));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(5L, "BOOKING", "SUCCESS"))
                .thenReturn(Optional.of(Payment.builder().id(99L).status("SUCCESS").build()));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = bookingService.confirmBooking(5L, "owner@test.com");

        assertEquals("CONFIRMED", resp.getStatus());
        verify(notificationService, times(1)).notifyBookingConfirmed(pending);
    }

    @Test
    void testConfirmBookingRejectsUnpaidBooking() {
        Booking pending = Booking.builder().id(51L).bookingCode("RNT-UNPAID").owner(owner).renter(renter)
                .vehicle(vehicle).status(BookingStatus.PENDING).build();

        when(bookingRepository.findById(51L)).thenReturn(Optional.of(pending));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(51L, "BOOKING", "SUCCESS"))
                .thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.confirmBooking(51L, "owner@test.com"));
        assertTrue(ex.getMessage().contains("before payment is completed"));
    }

    @Test
    void testStartRideRequiresPreInspection() {
        Booking confirmed = Booking.builder()
                .id(6L)
                .bookingCode("RNT-START")
                .vehicle(vehicle)
                .owner(owner)
                .renter(renter)
                .status(BookingStatus.CONFIRMED)
                .startTime(LocalDateTime.now().minusMinutes(5))
                .endTime(LocalDateTime.now().plusHours(2))
                .build();

        when(bookingRepository.findById(6L)).thenReturn(Optional.of(confirmed));
        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(6L, "BOOKING", "SUCCESS"))
                .thenReturn(Optional.of(Payment.builder().id(88L).status("SUCCESS").build()));
        when(inspectionRepository.existsByBookingIdAndInspectionType(6L, "PRE")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.startRide(6L, "renter@test.com"));
        assertTrue(ex.getMessage().contains("Pre-ride inspection"));
    }

    @Test
    void testStartRideRejectsUnpaidConfirmedBooking() {
        Booking confirmed = Booking.builder()
                .id(61L).bookingCode("RNT-FREE").vehicle(vehicle).owner(owner).renter(renter)
                .status(BookingStatus.CONFIRMED)
                .startTime(LocalDateTime.now().minusMinutes(5))
                .endTime(LocalDateTime.now().plusHours(2))
                .build();

        when(bookingRepository.findById(61L)).thenReturn(Optional.of(confirmed));
        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(61L, "BOOKING", "SUCCESS"))
                .thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.startRide(61L, "renter@test.com"));
        assertTrue(ex.getMessage().contains("Payment must be completed"));
    }

    @Test
    void testCancelConfirmedUnpaidBookingDoesNotCallRefund() {
        Booking confirmedUnpaid = Booking.builder()
                .id(62L).bookingCode("RNT-NOPAY").vehicle(vehicle).owner(owner).renter(renter)
                .status(BookingStatus.CONFIRMED)
                .startTime(LocalDateTime.now().plusHours(2))
                .endTime(LocalDateTime.now().plusHours(4))
                .totalHours(new BigDecimal("2.00"))
                .baseAmount(new BigDecimal("200.00"))
                .platformFee(new BigDecimal("30.00"))
                .securityDeposit(new BigDecimal("500.00"))
                .totalAmount(new BigDecimal("730.00"))
                .build();

        when(bookingRepository.findByIdForUpdate(62L)).thenReturn(Optional.of(confirmedUnpaid));
        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(62L, "BOOKING", "SUCCESS"))
                .thenReturn(Optional.empty());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = bookingService.cancelBooking(62L, "renter@test.com", "Changed plans");

        assertEquals("CANCELLED", resp.getStatus());
        verify(paymentService, never()).refundPayment(anyLong());
        verify(trackingService).clearTrackingCache(62L);
    }

    @Test
    void testCancelAlreadyCancelledBookingThrows() {
        Booking cancelled = Booking.builder()
                .id(63L).bookingCode("RNT-DUPCANCEL").vehicle(vehicle).owner(owner).renter(renter)
                .status(BookingStatus.CANCELLED)
                .build();

        when(bookingRepository.findByIdForUpdate(63L)).thenReturn(Optional.of(cancelled));
        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));

        assertThrows(BusinessException.class,
                () -> bookingService.cancelBooking(63L, "renter@test.com", "Duplicate cancel"));
        verify(paymentService, never()).refundPayment(anyLong());
    }

    @Test
    void testCompleteRideRequiresPostInspection() {
        Booking active = Booking.builder()
                .id(7L)
                .bookingCode("RNT-END")
                .vehicle(vehicle)
                .owner(owner)
                .renter(renter)
                .status(BookingStatus.ACTIVE)
                .build();

        when(bookingRepository.findById(7L)).thenReturn(Optional.of(active));
        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(inspectionRepository.existsByBookingIdAndInspectionType(7L, "POST")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.completeRide(7L, "owner@test.com"));
        assertTrue(ex.getMessage().contains("Post-ride inspection"));
    }

    @Test
    void testGetBookingByIdSplitsReviewedFlagsForRenter() {
        Booking completed = Booking.builder()
                .id(77L)
                .bookingCode("RNT-REV")
                .vehicle(vehicle)
                .owner(owner)
                .renter(renter)
                .status(BookingStatus.COMPLETED)
                .totalHours(new BigDecimal("2.00"))
                .baseAmount(new BigDecimal("200.00"))
                .build();

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findById(77L)).thenReturn(Optional.of(completed));
        when(reviewRepository.findSubmittedReviewTypes(1L, java.util.List.of(77L)))
                .thenReturn(java.util.List.<Object[]>of(new Object[]{77L, "RENTER_TO_VEHICLE"}));

        BookingResponse resp = bookingService.getBookingById(77L, "renter@test.com");

        assertTrue(resp.isHasReviewedVehicle());
        assertFalse(resp.isHasReviewedUser());
        assertFalse(resp.isHasReviewed());
    }

    @Test
    void testCreateBookingMultiDayFridayToMondayAppliesWeekendSurge() {
        LocalDateTime friday = LocalDateTime.now().plusWeeks(1)
                .with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.FRIDAY))
                .withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime monday = friday.plusDays(3); // spans Friday, Saturday, Sunday, Monday (72h)

        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        req.setStartTime(friday);
        req.setEndTime(monday);

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleAvailabilityRepository.existsBlockedWindow(1L, friday, monday)).thenReturn(false);
        when(bookingRepository.existsConflictingBooking(eq(1L), eq(friday), eq(monday), anyList())).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = bookingService.createBooking(req, "renter@test.com");

        assertTrue(resp.isSurgePriceApplied());
        // 72 hours * 100 = 7200; * 1.15 weekend surge = 8280.00
        assertEquals(new BigDecimal("8280.00"), resp.getBaseAmount());
    }
}
