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
import com.rently.repository.InspectionRepository;
import com.rently.repository.PaymentRepository;
import com.rently.repository.ReviewRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleAvailabilityRepository;
import com.rently.repository.VehicleRepository;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Lock;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingConcurrencyTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private VehicleAvailabilityRepository vehicleAvailabilityRepository;
    @Mock private InspectionRepository inspectionRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ReviewRepository reviewRepository;
    @Mock private UserRepository userRepository;
    @Mock private ChatService chatService;
    @Mock private NotificationService notificationService;
    @Mock private PaymentService paymentService;

    @InjectMocks
    private BookingService bookingService;

    @Test
    void vehicleRepositoryFindByIdForUpdateHasPessimisticWriteLock() throws NoSuchMethodException {
        Method method = VehicleRepository.class.getMethod("findByIdForUpdate", Long.class);
        Lock lockAnnotation = method.getAnnotation(Lock.class);
        assertNotNull(lockAnnotation, "findByIdForUpdate must declare @Lock");
        assertEquals(LockModeType.PESSIMISTIC_WRITE, lockAnnotation.value());
    }

    @Test
    void concurrentCreateBookingAllowsOnlyOneSuccessUnderRowLock() throws Exception {
        User owner = User.builder().id(10L).name("Owner").email("owner@test.com").build();
        User renter1 = User.builder().id(21L).name("Renter 1").email("r1@test.com").build();
        User renter2 = User.builder().id(22L).name("Renter 2").email("r2@test.com").build();

        Vehicle vehicle = Vehicle.builder()
                .id(1L)
                .owner(owner)
                .vehicleType(VehicleType.BIKE)
                .brand("Yamaha")
                .model("R15")
                .basePricePerHour(new BigDecimal("150.00"))
                .securityDeposit(new BigDecimal("1000.00"))
                .available(true)
                .mediaList(new ArrayList<>())
                .build();

        when(userRepository.findByEmail("r1@test.com")).thenReturn(Optional.of(renter1));
        when(userRepository.findByEmail("r2@test.com")).thenReturn(Optional.of(renter2));

        // Simulate InnoDB PESSIMISTIC_WRITE serialization and transactional visibility on slotBooked
        ReentrantLock dbRowLock = new ReentrantLock();
        AtomicBoolean slotBooked = new AtomicBoolean(false);

        when(vehicleRepository.findByIdForUpdate(1L)).thenAnswer(inv -> {
            dbRowLock.lock();
            return Optional.of(vehicle);
        });
        when(vehicleAvailabilityRepository.existsBlockedWindow(eq(1L), any(), any())).thenReturn(false);
        when(bookingRepository.existsConflictingBooking(eq(1L), any(), any(), anyList()))
                .thenAnswer(inv -> slotBooked.get());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(100L);
            slotBooked.set(true);
            return b;
        });

        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0);
        LocalDateTime end = start.plusHours(4);

        BookingRequest req = new BookingRequest();
        req.setVehicleId(1L);
        req.setStartTime(start);
        req.setEndTime(end);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Callable<BookingResponse> bookTaskR1 = () -> {
            ready.countDown();
            go.await(5, TimeUnit.SECONDS);
            try {
                return bookingService.createBooking(req, "r1@test.com");
            } finally {
                if (dbRowLock.isHeldByCurrentThread()) dbRowLock.unlock();
            }
        };

        Callable<BookingResponse> bookTaskR2 = () -> {
            ready.countDown();
            go.await(5, TimeUnit.SECONDS);
            try {
                return bookingService.createBooking(req, "r2@test.com");
            } finally {
                if (dbRowLock.isHeldByCurrentThread()) dbRowLock.unlock();
            }
        };

        Future<BookingResponse> f1 = pool.submit(bookTaskR1);
        Future<BookingResponse> f2 = pool.submit(bookTaskR2);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        go.countDown();

        int successes = 0;
        int conflicts = 0;
        for (Future<BookingResponse> f : List.of(f1, f2)) {
            try {
                BookingResponse res = f.get(5, TimeUnit.SECONDS);
                assertNotNull(res);
                successes++;
            } catch (Exception ex) {
                assertInstanceOf(BusinessException.class, ex.getCause());
                assertTrue(ex.getCause().getMessage().contains("already booked"));
                conflicts++;
            }
        }
        pool.shutdownNow();

        assertEquals(1, successes, "Exactly one concurrent booking should succeed");
        assertEquals(1, conflicts, "Second overlapping booking must fail with conflict error");
        verify(vehicleRepository, times(2)).findByIdForUpdate(1L);
    }
}
