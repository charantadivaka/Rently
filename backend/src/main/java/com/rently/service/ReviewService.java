package com.rently.service;

import com.rently.dto.review.ReviewRequest;
import com.rently.exception.BusinessException;
import com.rently.model.Booking;
import com.rently.model.Review;
import com.rently.model.User;
import com.rently.model.Vehicle;
import com.rently.model.enums.BookingStatus;
import com.rently.repository.BookingRepository;
import com.rently.repository.ReviewRepository;
import com.rently.repository.UserRepository;
import com.rently.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;

    private static final List<String> OFFENSIVE_WORDS = Arrays.asList("badword1", "badword2", "hate", "abuse");

    @Transactional
    public void createReview(ReviewRequest req, String reviewerEmail) {
        User reviewer = userRepository.findByEmail(reviewerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(req.getBookingId())
                .orElseThrow(() -> new BusinessException("Booking not found"));

        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BusinessException("Can only review completed bookings");
        }

        if (reviewRepository.existsByBookingIdAndReviewerId(booking.getId(), reviewer.getId())) {
            throw new BusinessException("You have already reviewed this booking");
        }

        String safeComment = filterOffensiveWords(req.getComment());

        User reviewee = req.getReviewType().equals("OWNER_TO_RENTER") ? booking.getRenter() : booking.getOwner();
        Vehicle vehicle = req.getReviewType().equals("RENTER_TO_VEHICLE") ? booking.getVehicle() : null;

        Review review = Review.builder()
                .booking(booking)
                .reviewer(reviewer)
                .reviewee(reviewee)
                .vehicle(vehicle)
                .rating(req.getRating())
                .comment(safeComment)
                .reviewType(req.getReviewType())
                .build();

        reviewRepository.save(review);

        // Update aggregates
        if (vehicle != null) {
            Double avg = reviewRepository.getAverageRatingForVehicle(vehicle.getId());
            if (avg != null) {
                vehicle.setAvgRating(BigDecimal.valueOf(avg));
                vehicleRepository.save(vehicle);
            }
        }
        
        if (reviewee != null) {
            Double avg = reviewRepository.getAverageRatingForUser(reviewee.getId());
            if (avg != null) {
                reviewee.setAvgRating(BigDecimal.valueOf(avg));
                reviewee.setTotalReviews(reviewee.getTotalReviews() + 1);
                userRepository.save(reviewee);
            }
        }
    }

    private String filterOffensiveWords(String text) {
        if (text == null || text.isBlank()) return text;
        String filtered = text;
        for (String word : OFFENSIVE_WORDS) {
            filtered = filtered.replaceAll("(?i)\\b" + word + "\\b", "***");
        }
        return filtered;
    }
}
