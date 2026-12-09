package com.rently.service;

import com.rently.dto.review.ReviewRequest;
import com.rently.exception.ForbiddenException;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.model.enums.UserRole;
import com.rently.repository.BookingRepository;
import com.rently.repository.ReviewRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private UserRepository userRepository;
    @Mock private VehicleRepository vehicleRepository;

    @InjectMocks
    private ReviewService reviewService;

    private User renter;
    private User owner;
    private User outsider;
    private Vehicle vehicle;
    private Booking booking;

    @BeforeEach
    void setUp() {
        renter = User.builder().id(1L).email("renter@test.com").role(UserRole.RENTER).build();
        owner = User.builder().id(2L).email("owner@test.com").role(UserRole.OWNER).totalReviews(0).build();
        outsider = User.builder().id(3L).email("outsider@test.com").role(UserRole.RENTER).build();
        vehicle = Vehicle.builder().id(5L).owner(owner).build();

        booking = Booking.builder()
                .id(10L)
                .renter(renter)
                .owner(owner)
                .vehicle(vehicle)
                .status(BookingStatus.COMPLETED)
                .build();
    }

    @Test
    void createReviewShouldRejectNonParticipant() {
        ReviewRequest req = new ReviewRequest();
        req.setBookingId(10L);
        req.setRating(5);
        req.setReviewType("RENTER_TO_VEHICLE");

        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> reviewService.createReview(req, "outsider@test.com"));
    }

    @Test
    void createReviewShouldRejectRenterSubmittingOwnerToRenterReview() {
        ReviewRequest req = new ReviewRequest();
        req.setBookingId(10L);
        req.setRating(1);
        req.setReviewType("OWNER_TO_RENTER");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> reviewService.createReview(req, "renter@test.com"));
    }

    @Test
    void vehicleReviewShouldOnlyUpdateVehicleRatingAndNotOwnerReviews() {
        ReviewRequest req = new ReviewRequest();
        req.setBookingId(10L);
        req.setRating(4);
        req.setReviewType("RENTER_TO_VEHICLE");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(reviewRepository.existsByBookingIdAndReviewerIdAndReviewType(10L, 1L, "RENTER_TO_VEHICLE"))
                .thenReturn(false);
        when(reviewRepository.getAverageRatingForVehicle(5L)).thenReturn(4.333333);

        reviewService.createReview(req, "renter@test.com");

        assertEquals(new BigDecimal("4.33"), vehicle.getAvgRating());
        assertEquals(0, owner.getTotalReviews());
        verify(vehicleRepository).save(vehicle);
        verify(userRepository, never()).save(owner);
    }
}
