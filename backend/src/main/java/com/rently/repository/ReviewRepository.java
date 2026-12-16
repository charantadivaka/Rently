package com.rently.repository;

import com.rently.model.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    @EntityGraph(attributePaths = {"reviewer", "booking"})
    Page<Review> findByVehicleIdOrderByCreatedAtDesc(Long vehicleId, Pageable pageable);

    @EntityGraph(attributePaths = {"reviewer", "booking"})
    Page<Review> findByRevieweeId(Long userId, Pageable pageable);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.vehicle.id = :vehicleId")
    Double getAverageRatingForVehicle(@Param("vehicleId") Long vehicleId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.reviewee.id = :userId AND r.reviewType IN ('OWNER_TO_RENTER', 'RENTER_TO_OWNER')")
    Double getAverageRatingForUser(@Param("userId") Long userId);

    long countByRevieweeIdAndReviewTypeIn(Long userId, List<String> reviewTypes);

    boolean existsByBookingIdAndReviewerIdAndReviewType(Long bookingId, Long reviewerId, String reviewType);

    @Query("SELECT r.booking.id, r.reviewType FROM Review r WHERE r.reviewer.id = :reviewerId AND r.booking.id IN :bookingIds")
    List<Object[]> findSubmittedReviewTypes(@Param("reviewerId") Long reviewerId, @Param("bookingIds") List<Long> bookingIds);
}
