package com.rently.service;

import com.rently.dto.review.ReviewRequest;
import com.rently.dto.review.ReviewResponse;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final List<String> USER_REVIEW_TYPES = List.of("OWNER_TO_RENTER", "RENTER_TO_OWNER");

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;

    @Value("${app.moderation.blocked-words:spam,scam,abuse,fraud}")
    private String blockedWordsCsv;

    @Transactional
    public void createReview(ReviewRequest req, String reviewerEmail) {
        User reviewer = userRepository.findByEmail(reviewerEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(req.getBookingId())
                .orElseThrow(() -> new BusinessException("Booking not found"));

        boolean isRenter = booking.getRenter().getId().equals(reviewer.getId());
        boolean isOwner = booking.getOwner().getId().equals(reviewer.getId());
        if (!isRenter && !isOwner) {
            throw new ForbiddenException("Only booking participants can submit a review");
        }

        String reviewType = req.getReviewType();
        if ("OWNER_TO_RENTER".equals(reviewType)) {
            if (!isOwner) {
                throw new ForbiddenException("Only the owner can submit an OWNER_TO_RENTER review");
            }
        } else if ("RENTER_TO_OWNER".equals(reviewType) || "RENTER_TO_VEHICLE".equals(reviewType)) {
            if (!isRenter) {
                throw new ForbiddenException("Only the renter can submit a renter review");
            }
        } else {
            throw new BusinessException("Invalid review type: " + reviewType);
        }

        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BusinessException("Can only review completed bookings");
        }

        if (reviewRepository.existsByBookingIdAndReviewerIdAndReviewType(booking.getId(), reviewer.getId(), reviewType)) {
            throw new BusinessException("You have already submitted this review type for this booking");
        }

        String safeComment = filterOffensiveWords(req.getComment());

        User reviewee = "OWNER_TO_RENTER".equals(reviewType) ? booking.getRenter() : booking.getOwner();
        Vehicle vehicle = "RENTER_TO_VEHICLE".equals(reviewType) ? booking.getVehicle() : null;

        Review review = Review.builder()
                .booking(booking)
                .reviewer(reviewer)
                .reviewee(reviewee)
                .vehicle(vehicle)
                .rating(req.getRating())
                .comment(safeComment)
                .reviewType(reviewType)
                .build();

        reviewRepository.save(review);

        // Update aggregates cleanly per target type
        if ("RENTER_TO_VEHICLE".equals(reviewType) && vehicle != null) {
            Double avg = reviewRepository.getAverageRatingForVehicle(vehicle.getId());
            if (avg != null) {
                vehicle.setAvgRating(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
                vehicleRepository.save(vehicle);
            }
        } else if (reviewee != null) {
            Double avg = reviewRepository.getAverageRatingForUser(reviewee.getId());
            if (avg != null) {
                reviewee.setAvgRating(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
                long count = reviewRepository.countByRevieweeIdAndReviewTypeIn(reviewee.getId(), USER_REVIEW_TYPES);
                reviewee.setTotalReviews((int) count);
                userRepository.save(reviewee);
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> getVehicleReviews(Long vehicleId, Pageable pageable) {
        return reviewRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleId, pageable)
                .map(ReviewResponse::fromEntity);
    }

    private String filterOffensiveWords(String text) {
        if (text == null || text.isBlank() || blockedWordsCsv == null || blockedWordsCsv.isBlank()) {
            return text;
        }
        String filtered = text;
        List<String> words = Arrays.stream(blockedWordsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        for (String word : words) {
            filtered = filtered.replaceAll("(?i)\\b" + java.util.regex.Pattern.quote(word) + "\\b", "***");
        }
        return filtered;
    }
}
