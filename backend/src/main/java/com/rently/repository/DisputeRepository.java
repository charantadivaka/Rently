package com.rently.repository;

import com.rently.model.Dispute;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DisputeRepository extends JpaRepository<Dispute, Long> {
    List<Dispute> findByBookingId(Long bookingId);

    @EntityGraph(attributePaths = {"booking", "booking.vehicle", "booking.owner", "booking.renter", "raisedBy", "resolvedBy"})
    List<Dispute> findByRaisedById(Long raisedById);

    @EntityGraph(attributePaths = {"booking", "booking.vehicle", "booking.owner", "booking.renter", "raisedBy", "resolvedBy"})
    List<Dispute> findByStatus(String status);

    long countByStatusIn(List<String> statuses);
}
