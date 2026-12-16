package com.rently.service;

import com.rently.dto.dispute.DisputeRequest;
import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.Dispute;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DisputeServiceTest {

    @Mock private DisputeRepository disputeRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private UserRepository userRepository;
    @Mock private VehicleRepository vehicleRepository;

    @InjectMocks
    private DisputeService disputeService;

    @Test
    void resolveDisputeShouldTransitionDisputedBookingToCompletedAndIncrementTotalTrips() {
        User admin = User.builder().id(99L).email("admin@rently.com").role(UserRole.ADMIN).build();
        Vehicle vehicle = Vehicle.builder().id(5L).totalTrips(3).build();
        Booking booking = Booking.builder().id(12L).vehicle(vehicle).status(BookingStatus.DISPUTED).build();
        Dispute dispute = Dispute.builder().id(3L).booking(booking).status("PENDING").build();

        when(userRepository.findByEmail("admin@rently.com")).thenReturn(Optional.of(admin));
        when(disputeRepository.findById(3L)).thenReturn(Optional.of(dispute));

        disputeService.resolveDispute(3L, "Deposit partially deducted", "admin@rently.com");

        assertEquals("RESOLVED", dispute.getStatus());
        assertEquals(BookingStatus.COMPLETED, booking.getStatus());
        assertEquals(4, vehicle.getTotalTrips());
        verify(bookingRepository).save(booking);
        verify(vehicleRepository).save(vehicle);
    }

    @Test
    void resolveDisputeRejectsBlankResolution() {
        assertThrows(BusinessException.class,
                () -> disputeService.resolveDispute(3L, "   ", "admin@rently.com"));
        verify(disputeRepository, never()).save(any());
    }

    @Test
    void raiseDisputeRejectsIneligibleStatusAndDuplicateOpenDispute() {
        User owner = User.builder().id(1L).email("owner@test.com").build();
        User renter = User.builder().id(2L).email("renter@test.com").build();

        Booking cancelled = Booking.builder().id(20L).owner(owner).renter(renter).status(BookingStatus.CANCELLED).build();
        DisputeRequest req = new DisputeRequest();
        req.setBookingId(20L);
        req.setReason("DAMAGE");
        req.setDescription("Scratch");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findById(20L)).thenReturn(Optional.of(cancelled));

        assertThrows(BusinessException.class, () -> disputeService.raiseDispute(req, "renter@test.com"));

        Booking active = Booking.builder().id(21L).owner(owner).renter(renter).status(BookingStatus.ACTIVE).build();
        req.setBookingId(21L);
        when(bookingRepository.findById(21L)).thenReturn(Optional.of(active));
        when(disputeRepository.findByBookingId(21L))
                .thenReturn(List.of(Dispute.builder().id(9L).status("PENDING").build()));

        assertThrows(BusinessException.class, () -> disputeService.raiseDispute(req, "renter@test.com"));
        verify(disputeRepository, never()).save(any());
    }
}
