package com.rently.service;

import com.rently.model.Booking;
import com.rently.model.Dispute;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.DisputeRepository;
import com.rently.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DisputeServiceTest {

    @Mock private DisputeRepository disputeRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private DisputeService disputeService;

    @Test
    void resolveDisputeShouldTransitionDisputedBookingToCompleted() {
        User admin = User.builder().id(99L).email("admin@rently.com").role(UserRole.ADMIN).build();
        Booking booking = Booking.builder().id(12L).status(BookingStatus.DISPUTED).build();
        Dispute dispute = Dispute.builder().id(3L).booking(booking).status("PENDING").build();

        when(userRepository.findByEmail("admin@rently.com")).thenReturn(Optional.of(admin));
        when(disputeRepository.findById(3L)).thenReturn(Optional.of(dispute));

        disputeService.resolveDispute(3L, "Deposit partially deducted", "admin@rently.com");

        assertEquals("RESOLVED", dispute.getStatus());
        assertEquals(BookingStatus.COMPLETED, booking.getStatus());
        verify(bookingRepository).save(booking);
    }
}
